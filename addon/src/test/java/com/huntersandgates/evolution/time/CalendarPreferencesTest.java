package com.huntersandgates.evolution.time;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarPreferencesTest {
    @Test void preferencesDefaultToNoOffsetsNoticesOrRestrictionsAndOnlyExplicitEditsAdvanceRevision() {
        var original = CalendarPreferences.defaults(42);
        assertEquals(0, original.revision()); assertTrue(original.countryOffsets().isEmpty());
        assertTrue(original.notices().isEmpty()); assertTrue(original.openings().isEmpty());
        assertSame(original, original.withOffset(0, 0, 0));
        var next = original.withOffset(0, 3, -840);
        assertEquals(1, next.revision()); assertEquals(-840, next.offset(3)); assertEquals(0, original.offset(3));
        assertSame(next, next.withOffset(1, 3, -840));
        assertThrows(IllegalStateException.class, () -> next.withOffset(0, 3, 60));
        assertEquals(Map.of(), next.withOffset(1, 3, 0).countryOffsets());
    }

    @Test void frozenCountriesAndNoticesUseOriginalIdsAndHaveNoInventedDefaults() {
        var notice = new CalendarPreferences.AnnualNotice("founding", 3, 7, 15, "Founding Day");
        var p = CalendarPreferences.defaults(42).withNotice(0, notice).withOffset(1, 3, 90);
        assertTrue(p.usesOnlyCountries(Set.of(0, 1, 2, 3)));
        assertFalse(p.usesOnlyCountries(Set.of(0, 1, 2)));
        var global = p.withoutNotice(2, 3, "founding").withOffset(3, 3, 0)
                .withNotice(4, new CalendarPreferences.AnnualNotice("world", -1, 1, 1, "New Year Gathering"));
        assertTrue(global.usesOnlyCountries(Set.of()));
        assertEquals(List.of(notice), p.notices());
        assertEquals("founding", p.withNotice(2, new CalendarPreferences.AnnualNotice("founding", 3, 7, 16, "New title")).notices().getFirst().id());
    }

    @Test void collectionInputsAreDefensiveAndCountryOffsetsCannotBecomeUnboundedOrNoncanonical() {
        var offsets = new HashMap<Integer, Integer>(); offsets.put(0, 840);
        var notices = new ArrayList<CalendarPreferences.AnnualNotice>();
        var p = new CalendarPreferences(42, 0, 1, offsets, notices, Map.of()); offsets.put(1, 60);
        assertEquals(Map.of(0, 840), p.countryOffsets());
        assertThrows(UnsupportedOperationException.class, () -> p.countryOffsets().put(2, 60));
        for (int bad : new int[]{-841, 841, Integer.MIN_VALUE, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> p.withOffset(0, 0, bad));
        assertThrows(IllegalArgumentException.class, () -> p.withOffset(0, 32, 1));
        assertThrows(IllegalArgumentException.class, () -> p.withOffset(0, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences(42, 0, 1, Map.of(0, 0), List.of(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences(42, 0, 2, Map.of(), List.of(), Map.of()));
    }

    @Test void annualNoticesRejectImpossibleDatesDuplicateIdsAndCapacityOverflowWithoutMutatingOriginal() {
        for (int[] date : new int[][]{{2, 29}, {4, 31}, {13, 1}, {1, 0}})
            assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences.AnnualNotice("event", 0, date[0], date[1], "Notice"));
        for (String title : List.of("", " not canonical", "line\nbreak", "§1style", "x".repeat(81)))
            assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences.AnnualNotice("event", 0, 1, 1, title));
        var one = new CalendarPreferences.AnnualNotice("event", 0, 1, 1, "Notice");
        assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences(42, 0, 1, Map.of(), List.of(one, one), Map.of()));
        var notices = new ArrayList<CalendarPreferences.AnnualNotice>();
        for (int i = 0; i < CalendarPreferences.MAX_NOTICES; i++) notices.add(new CalendarPreferences.AnnualNotice("n" + i, 0, 1, 1, "Notice " + i));
        var full = new CalendarPreferences(42, 7, 1, Map.of(), notices, Map.of());
        assertThrows(IllegalArgumentException.class, () -> full.withNotice(7, new CalendarPreferences.AnnualNotice("overflow", 0, 1, 1, "Too many")));
        assertEquals(64, full.notices().size());
        assertEquals(64, full.withNotice(7, new CalendarPreferences.AnnualNotice("n1", 0, 2, 28, "Updated notice")).notices().size());
    }

    @Test void revisionExhaustionDoesNotWrapAndRemovingAnOpeningRestoresItsAbsence() {
        var full = new CalendarPreferences(42, Long.MAX_VALUE, 1, Map.of(), List.of(), Map.of());
        assertSame(full, full.withOffset(Long.MAX_VALUE, 0, 0));
        assertThrows(ArithmeticException.class, () -> full.withOffset(Long.MAX_VALUE, 0, 1));
        var hours = new CalendarPreferences.OpeningWindow(31, 540, 1020);
        var configured = CalendarPreferences.defaults(42).withOpening(0, 0, CalendarPreferences.Service.SHOPS, hours);
        assertEquals(hours, configured.opening(0, CalendarPreferences.Service.SHOPS));
        assertTrue(configured.withOpening(1, 0, CalendarPreferences.Service.SHOPS, null).openings().isEmpty());
    }

    @Test void holidayClosuresAreExplicitCountryScopedAndCannotNameUnsupportedServiceBits() {
        var ordinary = new CalendarPreferences.AnnualNotice("notice", 0, 8, 18, "Local Gathering");
        assertEquals(0, ordinary.closedServices());
        assertFalse(CalendarPreferences.defaults(42).withNotice(0, ordinary).restricts(0, CalendarPreferences.Service.SHOPS));
        var holiday = new CalendarPreferences.AnnualNotice("holiday", 0, 8, 18, "Local Holiday", 5);
        assertTrue(holiday.closes(CalendarPreferences.Service.SHOPS)); assertTrue(holiday.closes(CalendarPreferences.Service.ACADEMY));
        assertFalse(holiday.closes(CalendarPreferences.Service.RESTAURANTS));
        var workshop = new CalendarPreferences.AnnualNotice("shift", 0, 8, 18, "Workshop Holiday", 8);
        assertTrue(workshop.closes(CalendarPreferences.Service.WORKSHOPS));
        assertFalse(workshop.closes(CalendarPreferences.Service.SHOPS));
        assertFalse(workshop.closes(CalendarPreferences.Service.RESTAURANTS));
        assertFalse(workshop.closes(CalendarPreferences.Service.ACADEMY));
        for (int mask : new int[]{-1, 32, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences.AnnualNotice("holiday", 0, 8, 18, "Local Holiday", mask));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPreferences.AnnualNotice("global", -1, 8, 18, "Global closure", 1));
    }
}
