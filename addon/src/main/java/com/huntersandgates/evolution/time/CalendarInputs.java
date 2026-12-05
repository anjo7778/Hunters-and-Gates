package com.huntersandgates.evolution.time;

import java.util.List;
import java.util.Locale;

/** Bounded text accepted by both the owner command and the existing phone review form. */
public final class CalendarInputs {
    private static final List<String> DAYS = List.of("mon", "tue", "wed", "thu", "fri", "sat", "sun");
    private CalendarInputs() {}
    public static CalendarPreferences.AnnualNotice notice(int country, String text) {
        bounded(text);
        String[] parts = text.strip().split("\\s+", 3);
        if (parts.length != 3 || !parts[1].matches("[0-9]{2}-[0-9]{2}"))
            throw new IllegalArgumentException("Enter: notice-id MM-DD Title (for example, founding 03-21 Founding Day)");
        return new CalendarPreferences.AnnualNotice(parts[0], country, Integer.parseInt(parts[1].substring(0, 2)),
                Integer.parseInt(parts[1].substring(3)), parts[2]);
    }
    public static CalendarPreferences.AnnualNotice holiday(int country, String text) {
        bounded(text);
        String[] parts = text.strip().split("\\s+", 4);
        if (parts.length != 4 || !parts[1].matches("[0-9]{2}-[0-9]{2}"))
            throw new IllegalArgumentException("Enter: holiday-id MM-DD shops,restaurants,academy,workshops Title; select only the services to close");
        int mask = 0;
        if (!parts[2].equalsIgnoreCase("none")) for (String value : parts[2].split(",", -1)) {
            CalendarPreferences.Service service;
            try { service = CalendarPreferences.Service.valueOf(value.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Select shops, restaurants, academy, workshops, public_transport or none for holiday closures"); }
            int bit = 1 << service.ordinal();
            if ((mask & bit) != 0) throw new IllegalArgumentException("Select each holiday closure service only once");
            mask |= bit;
        }
        return new CalendarPreferences.AnnualNotice(parts[0], country, Integer.parseInt(parts[1].substring(0, 2)),
                Integer.parseInt(parts[1].substring(3)), parts[3], mask);
    }
    public static String closureText(CalendarPreferences.AnnualNotice notice) {
        if (notice.closedServices() == 0) return "No service closures";
        return "Closes " + java.util.Arrays.stream(CalendarPreferences.Service.values()).filter(notice::closes)
                .map(service -> service.name().toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.joining(", "));
    }
    public static CalendarPreferences.OpeningWindow hours(String text) {
        bounded(text);
        if (text.strip().equalsIgnoreCase("off")) return null;
        String[] parts = text.strip().split("\\s+");
        if (parts.length != 2 || !parts[0].matches("[0-2][0-9]:[0-5][0-9]-[0-2][0-9]:[0-5][0-9]"))
            throw new IllegalArgumentException("Enter HH:MM-HH:MM daily, weekdays, weekends or Mon,Tue,…; enter off to remove the restriction");
        String days = parts[1].toLowerCase(Locale.ROOT);
        int mask = switch (days) {
            case "daily" -> 127;
            case "weekdays" -> 31;
            case "weekends" -> 96;
            default -> weekdays(days);
        };
        return new CalendarPreferences.OpeningWindow(mask, minute(parts[0].substring(0, 5)), minute(parts[0].substring(6)));
    }
    public static String hoursText(CalendarPreferences.OpeningWindow window) {
        if (window == null) return "Off · original service admission";
        String days = switch (window.weekdays()) {
            case 127 -> "daily";
            case 31 -> "weekdays";
            case 96 -> "weekends";
            default -> java.util.stream.IntStream.range(0, 7).filter(i -> (window.weekdays() & (1 << i)) != 0)
                    .mapToObj(i -> DAYS.get(i)).collect(java.util.stream.Collectors.joining(","));
        };
        return CalendarLocalTime.clock(window.opensMinute()) + "–" + CalendarLocalTime.clock(window.closesMinute()) + " " + days
                + (window.opensMinute() > window.closesMinute() ? " (through next morning)" : "");
    }
    private static int minute(String text) { return Integer.parseInt(text.substring(0, 2)) * 60 + Integer.parseInt(text.substring(3)); }
    private static int weekdays(String text) {
        int mask = 0;
        for (String day : text.split(",", -1)) {
            int bit = DAYS.indexOf(day);
            if (bit < 0 || (mask & (1 << bit)) != 0) throw new IllegalArgumentException("Use each selected weekday once: Mon,Tue,Wed,Thu,Fri,Sat,Sun");
            mask |= 1 << bit;
        }
        return mask;
    }
    private static void bounded(String text) {
        if (text == null || text.length() > 128 || text.isBlank()) throw new IllegalArgumentException("Enter 1–128 characters");
    }
}
