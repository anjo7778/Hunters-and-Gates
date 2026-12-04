package com.huntersandgates.evolution.time;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** A bounded display of the one saved clock. Local offsets never change its order or native elapsed time. */
public record CalendarLocalTime(long civilDay, int minute, int offsetMinutes) {
    public CalendarLocalTime {
        if (civilDay < -1 || civilDay > CalendarPosition.MAX_SOLAR_DAY + 2 || minute < 0 || minute >= 1440
                || offsetMinutes < -CalendarPreferences.MAX_OFFSET_MINUTES || offsetMinutes > CalendarPreferences.MAX_OFFSET_MINUTES)
            throw new IllegalArgumentException("Unsupported local calendar projection");
    }

    public static CalendarLocalTime at(CalendarPosition position, int offsetMinutes) {
        Objects.requireNonNull(position);
        if (offsetMinutes < -CalendarPreferences.MAX_OFFSET_MINUTES || offsetMinutes > CalendarPreferences.MAX_OFFSET_MINUTES)
            throw new IllegalArgumentException("Unsupported local calendar offset");
        // A civil minute can end at a fractional native solar unit (for example 09:01).
        // Preserve the saved rational fraction instead of rounding through nativeDayTime().
        var denominator = position.denominator();
        var civilUnits = denominator.multiply(java.math.BigInteger.valueOf(position.phase().start() + 6_000L))
                .add(position.numerator().multiply(java.math.BigInteger.valueOf(position.phase().span())))
                .mod(denominator.multiply(java.math.BigInteger.valueOf(24_000)));
        int exactMinute = civilUnits.multiply(java.math.BigInteger.valueOf(60))
                .divide(denominator.multiply(java.math.BigInteger.valueOf(1_000))).intValueExact();
        int minutes = exactMinute + offsetMinutes;
        return new CalendarLocalTime(Math.addExact(position.civilDay(), Math.floorDiv(minutes, 1440)),
                Math.floorMod(minutes, 1440), offsetMinutes);
    }

    public boolean hasDate() { return civilDay >= 0; }
    public Optional<CivilCalendar> date() {
        return hasDate() ? Optional.of(CivilCalendar.fromCivilDay(civilDay)) : Optional.empty();
    }
    public String clockText() { return clock(minute); }
    public String dateText() {
        if (!hasDate()) return "Before the calendar epoch · " + clockText();
        var date = CivilCalendar.fromCivilDay(civilDay);
        return "Year " + date.year() + " · " + word(date.weekday().name()) + ", "
                + word(date.month().name()) + " " + date.dayOfMonth() + " · " + clockText();
    }
    public String seasonText() {
        return date().map(d -> word(d.northernReferenceSeason().name())).orElse("not yet dated");
    }
    public String offsetText() {
        int absolute = Math.abs(offsetMinutes);
        return String.format(Locale.ROOT, "%s%02d:%02d", offsetMinutes < 0 ? "−" : "+", absolute / 60, absolute % 60);
    }
    public static String clock(int minute) {
        if (minute < 0 || minute >= 1440) throw new IllegalArgumentException("Invalid clock minute");
        return String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60);
    }
    private static String word(String value) { return value.substring(0, 1) + value.substring(1).toLowerCase(Locale.ROOT); }

    /** Global notices recur on each region's local date; country notices retain their original country ID. */
    public List<Occurrence> upcoming(CalendarPreferences preferences, int country) {
        Objects.requireNonNull(preferences);
        if (!hasDate()) return List.of();
        int day = (int) (civilDay % CivilCalendar.DAYS_PER_YEAR);
        return preferences.notices().stream().filter(n -> n.country() == CalendarPreferences.WORLD || n.country() == country)
                .map(n -> new Occurrence(n, Math.floorMod(n.dayOfYear() - day, CivilCalendar.DAYS_PER_YEAR)))
                .sorted(Comparator.comparingInt(Occurrence::daysAway).thenComparingInt(o -> o.notice().country())
                        .thenComparing(o -> o.notice().id())).toList();
    }

    public record Occurrence(CalendarPreferences.AnnualNotice notice, int daysAway) {
        public Occurrence {
            Objects.requireNonNull(notice);
            if (daysAway < 0 || daysAway >= CivilCalendar.DAYS_PER_YEAR)
                throw new IllegalArgumentException("Invalid annual recurrence");
        }
    }
}
