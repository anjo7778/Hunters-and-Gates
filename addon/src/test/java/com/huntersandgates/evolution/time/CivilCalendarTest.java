package com.huntersandgates.evolution.time;

import java.time.DayOfWeek;
import java.time.Month;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivilCalendarTest {
    @Test void allDaysInTwoYearsMatchTheFixedMonthLengths() {
        long day = 0;
        for (int year = 1; year <= 2; year++)
            for (Month month : Month.values())
                for (int date = 1; date <= month.length(false); date++, day++) {
                    var civil = CivilCalendar.fromCivilDay(day);
                    assertEquals(year, civil.year());
                    assertEquals(month, civil.month());
                    assertEquals(date, civil.dayOfMonth());
                    assertEquals(DayOfWeek.of((int) (day % 7) + 1), civil.weekday());
                }
        assertEquals(730, day);
    }

    @Test void midnightNotSolarWrapChangesCivilDate() {
        assertEquals(1, CivilCalendar.fromCivilDay(CalendarPosition.fromNativeDayTime(17_999).civilDay()).dayOfMonth());
        assertEquals(2, CivilCalendar.fromCivilDay(CalendarPosition.fromNativeDayTime(18_000).civilDay()).dayOfMonth());
        assertEquals(2, CivilCalendar.fromCivilDay(CalendarPosition.fromNativeDayTime(24_000).civilDay()).dayOfMonth());
    }

    @Test void seasonsAndVeryLargeDatesStayBounded() {
        assertEquals(CivilCalendar.Season.WINTER, CivilCalendar.fromCivilDay(0).northernReferenceSeason());
        assertEquals(CivilCalendar.Season.SPRING, CivilCalendar.fromCivilDay(59).northernReferenceSeason());
        assertEquals(CivilCalendar.Season.SUMMER, CivilCalendar.fromCivilDay(151).northernReferenceSeason());
        assertEquals(CivilCalendar.Season.AUTUMN, CivilCalendar.fromCivilDay(243).northernReferenceSeason());
        var last = CivilCalendar.fromCivilDay(Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE / 365 + 1, last.year());
        assertThrows(IllegalArgumentException.class, () -> CivilCalendar.fromCivilDay(-1));
        assertThrows(IllegalArgumentException.class, () -> new CivilCalendar(1, Month.FEBRUARY, 29, DayOfWeek.MONDAY));
    }
}
