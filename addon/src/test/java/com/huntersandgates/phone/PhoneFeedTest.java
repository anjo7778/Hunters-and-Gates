package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneFeedTest {
    private static PhoneFeed.Source report(UUID id, int day, boolean anonymous, boolean verified) {
        return new PhoneFeed.Source(id, "GATE", "Private name", "Private identifying detail", 2, day, anonymous, verified);
    }
    @Test void boundedNewestFirstAndDuplicateEventsAreNotRepeated() {
        var list = new ArrayList<PhoneFeed.Source>();
        for (int i = 0; i < 30; i++) list.add(report(UUID.randomUUID(), i, false, true));
        list.add(list.getLast());
        var result = PhoneFeed.project(list);
        assertTrue(result.available());
        assertEquals(20, result.reports().size());
        assertEquals(29, result.reports().getFirst().cycle());
        assertEquals(10, result.reports().getLast().cycle());
    }
    @Test void anonymousTextIsRedactedAndVerificationIsNotInvented() {
        var r = PhoneFeed.project(List.of(report(UUID.randomUUID(), 7, true, false))).reports().getFirst();
        assertFalse(r.title().contains("Private name"));
        assertFalse(r.detail().contains("Private identifying detail"));
        assertFalse(r.verified());
        assertEquals(7, r.cycle());
    }
    @Test void emptyAndUnavailableAreDifferentAndImmutable() {
        assertTrue(PhoneFeed.project(List.of()).available());
        assertFalse(PhoneFeed.unavailable().available());
        assertThrows(UnsupportedOperationException.class, () -> PhoneFeed.unavailable().reports().add(
                new PhoneFeed.Report("x", "y", 0, 0, false)));
        assertThrows(IllegalArgumentException.class, () -> new PhoneFeed.Snapshot(false,
                List.of(new PhoneFeed.Report("x", "y", 0, 0, false))));
    }
}
