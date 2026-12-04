package com.huntersandgates.evolution.time;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EcologyDayAnchorTest {
    @Test void legacyDomainRetainsExistingDaysAndItsPartialDay() {
        var anchor = EcologyDayAnchor.legacy(59_000, 999);
        assertFalse(anchor.calendarDriven()); assertEquals(2, anchor.day(59_000, 999));
        assertEquals(2, anchor.day(71_999, 999)); assertEquals(3, anchor.day(72_000, 999));
    }

    @Test void activationKeepsOldNumericDatesWhileFutureMidnightsAdvanceAtCalendarSpeed() {
        var anchor = EcologyDayAnchor.legacy(59_000, 999).switchMode(true, 59_000, 999, 999);
        assertEquals(2, anchor.day(59_000, 999));
        assertEquals(2, anchor.day(59_000 + 100_000, 999));
        assertEquals(3, anchor.day(59_000 + 100_001, 1000));
        assertEquals(4, anchor.day(59_000 + 226_000, 1001));
    }

    @Test void disablingAndLaterReenablingCannotCreateAFastTimeCatchUpJump() {
        var on = new EcologyDayAnchor(2, 59_000, 999, true);
        var off = on.switchMode(false, 1_000_000, 1001, 1001);
        assertEquals(4, off.day(1_000_000, 1001));
        assertEquals(4, off.day(1_023_999, 1001)); assertEquals(5, off.day(1_024_000, 1001));
        // An explicit native /time command may change the solar baseline; its
        // giant date jump is not translated into ecology history on reactivation.
        var again = off.switchMode(true, 1_024_000, 1001, 70000);
        assertEquals(5, again.day(1_024_000, 70000)); assertEquals(6, again.day(1_150_000, 70001));
    }

    @Test void statePolicyChangesCarryTheAnchorInTheSameSavedRecord() {
        var initial = LivingTimeState.create(42, 59_000, 24_000, UUID.randomUUID());
        var active = initial.configure(0, initial.settings().withEnabled(true), 72_000, 24_000, UUID.randomUUID());
        assertTrue(active.ecology().calendarDriven()); assertEquals(3, active.ecology().day(72_000, active.position().civilDay()));
        var disabled = active.configure(1, active.settings().withEnabled(false), 100_000, 30_000, UUID.randomUUID());
        assertFalse(disabled.ecology().calendarDriven()); assertEquals(3, disabled.ecology().day(100_000, 99999));
    }

    @Test void rollbackAndNumericExhaustionCannotRewriteOldIncidentDates() {
        var nativeAnchor = new EcologyDayAnchor(4, 1000, 5, false);
        assertThrows(IllegalStateException.class, () -> nativeAnchor.day(999, 5));
        var calendarAnchor = new EcologyDayAnchor(4, 1000, 5, true);
        assertThrows(IllegalStateException.class, () -> calendarAnchor.day(1001, 4));
        var exhausted = new EcologyDayAnchor(CalendarPosition.MAX_SOLAR_DAY, 1000, 5, true);
        assertThrows(IllegalStateException.class, () -> exhausted.day(1001, 6));
    }
}
