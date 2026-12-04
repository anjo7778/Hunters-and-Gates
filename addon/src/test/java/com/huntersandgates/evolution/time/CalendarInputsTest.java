package com.huntersandgates.evolution.time;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarInputsTest {
    @Test void sharedOwnerInputsAcceptExplicitOffsetsDatesAndBoundedDailyOrOvernightWindows() {
        var notice = CalendarInputs.notice(2, "founding 03-21 Founding Day");
        assertEquals(2, notice.country()); assertEquals(3, notice.month()); assertEquals(21, notice.day()); assertEquals("Founding Day", notice.title());
        assertEquals(new CalendarPreferences.OpeningWindow(31, 540, 1020), CalendarInputs.hours("09:00-17:00 weekdays"));
        assertEquals(new CalendarPreferences.OpeningWindow(96, 22 * 60, 2 * 60), CalendarInputs.hours("22:00-02:00 Sat,Sun"));
        assertEquals(new CalendarPreferences.OpeningWindow(127, 0, 1439), CalendarInputs.hours("00:00-23:59 daily"));
        assertNull(CalendarInputs.hours("off"));
    }

    @Test void malformedNamesLeapDatesDuplicateWeekdaysAndUnsupportedHoursAreRejected() {
        for (String text : List.of("event 02-29 Leap day", "event 04-31 Bad date", "Event 01-01 Not canonical", "event 1-1 Missing zero", "missing title", "x".repeat(129)))
            assertThrows(IllegalArgumentException.class, () -> CalendarInputs.notice(0, text), text);
        for (String text : List.of("24:00-01:00 daily", "09:00-09:00 daily", "09:00-17:00 Mon,Mon", "09:00-17:00 Funday",
                "9:00-17:00 daily", "09:60-17:00 daily", "09:00-17:00", ""))
            assertThrows(IllegalArgumentException.class, () -> CalendarInputs.hours(text), text);
    }

    @Test void everyAdvertisedPresetHasExactTotalAndDoesNotImplicitlyEnableTheClock() {
        assertEquals(List.of(20, 40, 60, 105, 120, 240, 1440), CalendarPresets.ALL.stream().map(CalendarPresets.Preset::totalMinutes).toList());
        for (var preset : CalendarPresets.ALL) {
            assertEquals(preset.totalMinutes() * 1200L, preset.settings(false).cycleTicks());
            assertFalse(preset.settings(false).enabled()); assertTrue(preset.settings(true).enabled());
            assertEquals(preset.sunrise(), preset.sunset());
        }
        assertEquals(LivingTimeSettings.defaults(), CalendarPresets.select(105).settings(false));
        assertThrows(IllegalArgumentException.class, () -> CalendarPresets.select(100));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPresets.Preset(20, 5, 5, 5, 4));
    }

    @Test void holidayFormNamesOnlySelectedClosuresAndCannotInventAGlobalOrUnknownService() {
        var holiday = CalendarInputs.holiday(2, "local 08-18 shops,academy Local Holiday");
        assertEquals(5, holiday.closedServices()); assertEquals(2, holiday.country());
        assertEquals(0, CalendarInputs.holiday(2, "local 08-18 none Local Notice").closedServices());
        for (String bad : List.of("local 08-18 shops,shops Duplicate", "local 08-18 trains Unsupported", "local 02-29 shops Leap day"))
            assertThrows(IllegalArgumentException.class, () -> CalendarInputs.holiday(2, bad));
        assertThrows(IllegalArgumentException.class, () -> CalendarInputs.holiday(-1, "local 08-18 shops Global closure"));
    }
}
