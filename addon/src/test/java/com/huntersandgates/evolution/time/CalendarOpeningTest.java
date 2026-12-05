package com.huntersandgates.evolution.time;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarOpeningTest {
    private static LivingTimeServer.Snapshot clock(long civilDay, int minute, boolean enabled, boolean healthy, boolean paused) {
        return new LivingTimeServer.Snapshot(healthy, enabled, paused, 0, LivingTimeSettings.defaults().withEnabled(enabled),
                UUID.fromString("20c9ac97-f6c5-41b5-8092-92f02447b348"), CalendarLocalTimeTest.at(civilDay, minute),
                paused ? LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE : LivingTimeState.PauseReason.NONE, "fixture");
    }

    @Test void workshopStartsUseOnlyTheirOwnOptInLocalScheduleAndHoliday() {
        var service = CalendarPreferences.Service.WORKSHOPS;
        var off = CalendarPreferences.defaults(42);
        assertTrue(CalendarOpening.assess(off, 0, service, null).open());
        var hours = off.withOpening(0, 0, service, new CalendarPreferences.OpeningWindow(31, 540, 1020));
        var now = clock(7, 480, true, true, false);
        assertFalse(CalendarOpening.assess(hours, 0, service, now).open());
        assertTrue(CalendarOpening.assess(hours.withOffset(1, 0, 60), 0, service, now).open());
        assertTrue(CalendarOpening.assess(hours, 0, CalendarPreferences.Service.SHOPS, null).open());
        assertTrue(CalendarOpening.assess(hours, 1, service, null).open());
        assertFalse(CalendarOpening.assess(hours, 0, service, clock(7, 600, false, true, false)).open());
        var holiday = hours.withNotice(1, new CalendarPreferences.AnnualNotice("work", 0, 1, 8, "Workshop Holiday", 8));
        assertFalse(CalendarOpening.assess(holiday, 0, service, clock(7, 600, true, true, false)).open());
        assertTrue(CalendarOpening.assess(holiday, 0, CalendarPreferences.Service.ACADEMY, null).open());
        assertEquals(7, now.position().civilDay());
        assertEquals(480, CalendarLocalTime.at(now.position(), 0).minute());
    }

    @Test void unconfiguredServicesKeepOriginalAdmissionEvenWhenClockDisabledOrUnavailable() {
        var p = CalendarPreferences.defaults(42);
        assertTrue(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, null).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(7, 0, false, false, true)).restricted());
        var configured = p.withOpening(0, 0, CalendarPreferences.Service.SHOPS, new CalendarPreferences.OpeningWindow(127, 540, 1020));
        assertTrue(CalendarOpening.assess(configured, 1, CalendarPreferences.Service.SHOPS, null).open());
        assertTrue(CalendarOpening.assess(configured, 0, CalendarPreferences.Service.ACADEMY, null).open());
    }

    @Test void configuredHoursFailClosedOnDisabledPausedOrUnreadableClockAndRespectExactBoundaries() {
        var p = CalendarPreferences.defaults(42).withOpening(0, 0, CalendarPreferences.Service.SHOPS,
                new CalendarPreferences.OpeningWindow(31, 540, 1020));
        for (var unavailable : new LivingTimeServer.Snapshot[]{null, clock(7, 540, false, true, false),
                clock(7, 540, true, false, false), clock(7, 540, true, true, true)})
            assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, unavailable).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(7, 539, true, true, false)).open());
        assertTrue(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(7, 540, true, true, false)).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(7, 1020, true, true, false)).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(12, 720, true, true, false)).open());
        var fractionalMinute = p.withOpening(p.revision(), 0, CalendarPreferences.Service.SHOPS, new CalendarPreferences.OpeningWindow(31, 541, 542));
        assertTrue(CalendarOpening.assess(fractionalMinute, 0, CalendarPreferences.Service.SHOPS, clock(7, 541, true, true, false)).open());
        assertFalse(CalendarOpening.assess(fractionalMinute, 0, CalendarPreferences.Service.SHOPS, clock(7, 542, true, true, false)).open());
    }

    @Test void overnightHoursBelongToOpeningDayRatherThanMorningWeekday() {
        var fridayNight = new CalendarPreferences.OpeningWindow(1 << 4, 22 * 60, 2 * 60);
        assertFalse(fridayNight.open(new CalendarLocalTime(4, 21 * 60, 0)));
        assertTrue(fridayNight.open(new CalendarLocalTime(4, 22 * 60, 0)));
        assertTrue(fridayNight.open(new CalendarLocalTime(5, 60, 0)));
        assertFalse(fridayNight.open(new CalendarLocalTime(5, 2 * 60, 0)));
        assertFalse(fridayNight.open(new CalendarLocalTime(6, 60, 0)));
        assertFalse(new CalendarPreferences.OpeningWindow(127, 22 * 60, 2 * 60).open(new CalendarLocalTime(0, 60, 0)));
    }

    @Test void localOffsetControlsAdmissionWithoutChangingClockPositionOrOriginalElapsedCounters() {
        var base = CalendarPreferences.defaults(42).withOpening(0, 0, CalendarPreferences.Service.ACADEMY,
                new CalendarPreferences.OpeningWindow(31, 540, 1020));
        var clock = clock(7, 480, true, true, false); var point = clock.position();
        assertFalse(CalendarOpening.assess(base, 0, CalendarPreferences.Service.ACADEMY, clock).open());
        assertTrue(CalendarOpening.assess(base.withOffset(1, 0, 60), 0, CalendarPreferences.Service.ACADEMY, clock).open());
        assertSame(point, clock.position()); assertEquals(1, base.revision());
    }

    @Test void selectedNationalHolidayClosesOnlyItsCountryAndServicesOnTheLocalAnnualDate() {
        var p = CalendarPreferences.defaults(42).withNotice(0,
                new CalendarPreferences.AnnualNotice("local", 0, 1, 9, "Local Holiday", 5)).withOffset(1, 0, 120);
        var beforeMidnightInWorld = clock(7, 23 * 60, true, true, false);
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, beforeMidnightInWorld).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.ACADEMY, beforeMidnightInWorld).open());
        assertTrue(CalendarOpening.assess(p, 0, CalendarPreferences.Service.RESTAURANTS, null).open());
        assertTrue(CalendarOpening.assess(p, 1, CalendarPreferences.Service.SHOPS, null).open());
        assertTrue(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(8, 23 * 60, true, true, false)).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(372, 23 * 60, true, true, false)).open());
        assertFalse(CalendarOpening.assess(p, 0, CalendarPreferences.Service.SHOPS, clock(8, 23 * 60, false, true, false)).open());
        assertEquals(7, beforeMidnightInWorld.position().civilDay());
    }
}
