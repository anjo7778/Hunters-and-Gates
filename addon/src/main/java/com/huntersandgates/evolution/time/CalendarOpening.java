package com.huntersandgates.evolution.time;

import java.util.Objects;

/** Prospective action admission only. Existing native work, custody, wages and journeys are never advanced here. */
public record CalendarOpening(boolean restricted, boolean open, String message) {
    public CalendarOpening { Objects.requireNonNull(message); }
    public static CalendarOpening unrestricted() {
        return new CalendarOpening(false, true, "Opening schedule is off; the original service determines availability.");
    }
    public static CalendarOpening unavailable(String message) { return new CalendarOpening(true, false, message); }

    public static CalendarOpening assess(CalendarPreferences preferences, int country, CalendarPreferences.Service service,
                                         LivingTimeServer.Snapshot clock) {
        Objects.requireNonNull(preferences); Objects.requireNonNull(service);
        var hours = preferences.opening(country, service);
        if (!preferences.restricts(country, service)) return unrestricted();
        if (clock == null || !clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null)
            return unavailable(service.label() + " follow an owner-selected schedule. A healthy active Living Time clock is required for new admissions.");
        var local = CalendarLocalTime.at(clock.position(), preferences.offset(country));
        if (!local.hasDate()) return unavailable(service.label() + " begin when this region reaches the calendar epoch.");
        int annualDay = (int) (local.civilDay() % CivilCalendar.DAYS_PER_YEAR);
        var holiday = preferences.notices().stream().filter(n -> n.country() == country && n.closes(service) && n.dayOfYear() == annualDay).findFirst();
        if (holiday.isPresent()) return unavailable(service.label() + " are closed for the owner-authored holiday “"
                + holiday.get().title() + "” on this local date.");
        if (hours == null) return new CalendarOpening(true, true, service.label() + " have no selected holiday closure on this local date; original service admission applies.");
        boolean open = hours.open(local);
        return new CalendarOpening(true, open, service.label() + (open ? " are open" : " are closed")
                + " at local " + local.clockText() + ". Hours: " + CalendarInputs.hoursText(hours) + ".");
    }
}
