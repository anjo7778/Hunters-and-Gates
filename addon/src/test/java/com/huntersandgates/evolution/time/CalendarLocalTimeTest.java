package com.huntersandgates.evolution.time;

import java.time.DayOfWeek;
import java.time.Month;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarLocalTimeTest {
    static CalendarPosition at(long civilDay, int minute) {
        long units = Math.addExact(Math.multiplyExact(civilDay, 24_000), minute * 1000L / 60 - 6_000);
        if (units < 0) throw new IllegalArgumentException("Test position precedes native epoch");
        var whole = CalendarPosition.fromNativeDayTime(units);
        return new CalendarPosition(whole.solarDay(), whole.phase(),
                java.math.BigInteger.valueOf((units % 24_000 - whole.phase().start()) * 60 + minute * 1000L % 60),
                java.math.BigInteger.valueOf(whole.phase().span() * 60L));
    }

    @Test void offsetsCrossMidnightMonthYearAndWeekdayUsingOneClockWithoutChangingIt() {
        for (int minute = 0; minute < 1440; minute++) {
            var exact = CalendarLocalTime.at(at(7, minute), 0);
            assertEquals(7, exact.civilDay()); assertEquals(minute, exact.minute(), "Exact fractional solar minute " + minute);
        }
        var original = at(364, 23 * 60);
        long nativeTime = original.nativeDayTime();
        var next = CalendarLocalTime.at(original, 120);
        assertEquals(365, next.civilDay()); assertEquals(60, next.minute());
        assertEquals(2, next.date().orElseThrow().year()); assertEquals(Month.JANUARY, next.date().orElseThrow().month());
        assertEquals(1, next.date().orElseThrow().dayOfMonth()); assertEquals(DayOfWeek.TUESDAY, next.date().orElseThrow().weekday());
        assertEquals(nativeTime, original.nativeDayTime());
        var previous = CalendarLocalTime.at(at(59, 0), -60);
        assertEquals(Month.FEBRUARY, previous.date().orElseThrow().month()); assertEquals(28, previous.date().orElseThrow().dayOfMonth());
        assertEquals(23 * 60, previous.minute());
    }

    @Test void negativeOffsetBeforeCalendarEpochRemainsExplicitAndDoesNotInventYearZeroOrMonday() {
        var projected = CalendarLocalTime.at(CalendarPosition.fromNativeDayTime(0), -840);
        assertEquals(-1, projected.civilDay()); assertEquals(16 * 60, projected.minute());
        assertTrue(projected.date().isEmpty()); assertFalse(projected.hasDate());
        assertTrue(projected.dateText().startsWith("Before the calendar epoch"));
        var notices = CalendarPreferences.defaults(42).withNotice(0,
                new CalendarPreferences.AnnualNotice("newyear", -1, 1, 1, "New Year"));
        assertTrue(projected.upcoming(notices, 0).isEmpty());
    }

    @Test void annualNoticesAreCountryScopedRepeatAfterYearBoundaryAndUseNoLeapReroll() {
        var p = CalendarPreferences.defaults(42)
                .withNotice(0, new CalendarPreferences.AnnualNotice("global", -1, 1, 1, "Shared notice"))
                .withNotice(1, new CalendarPreferences.AnnualNotice("local", 0, 12, 31, "Local notice"))
                .withNotice(2, new CalendarPreferences.AnnualNotice("foreign", 1, 12, 31, "Other country"));
        var local = CalendarLocalTime.at(at(364, 12 * 60), 0);
        var events = local.upcoming(p, 0);
        assertEquals(2, events.size()); assertEquals("local", events.getFirst().notice().id()); assertEquals(0, events.getFirst().daysAway());
        assertEquals("global", events.get(1).notice().id()); assertEquals(1, events.get(1).daysAway());
        var nextYear = CalendarLocalTime.at(at(365, 12 * 60), 0).upcoming(p, 0);
        assertEquals("global", nextYear.getFirst().notice().id()); assertEquals(0, nextYear.getFirst().daysAway());
        assertEquals(364, nextYear.get(1).daysAway());
    }

    @Test void maximumSupportedClockAndBothOffsetExtremesRemainBounded() {
        var point = CalendarPosition.fromNativeDayTime(CalendarPosition.MAX_SOLAR_DAY * 24_000 + 23_999);
        var east = CalendarLocalTime.at(point, 840); var west = CalendarLocalTime.at(point, -840);
        assertTrue(east.date().isPresent()); assertTrue(west.date().isPresent());
        assertEquals("+14:00", east.offsetText()); assertEquals("−14:00", west.offsetText());
        assertThrows(IllegalArgumentException.class, () -> CalendarLocalTime.at(point, 841));
        assertThrows(IllegalArgumentException.class, () -> CalendarLocalTime.at(point, Integer.MIN_VALUE));
    }
}
