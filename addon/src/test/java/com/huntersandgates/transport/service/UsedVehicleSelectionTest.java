package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UsedVehicleSelectionTest {
    private final UUID viewer = new UUID(1, 7), guild = new UUID(1, 8);
    private final UsedVehicleSelection browser = new UsedVehicleSelection();

    private static Vehicle stock(int id, long mileage) {
        return new Vehicle(new UUID(1, id), new Actor(ActorKind.PUBLIC, new UUID(0, 1)),
                "huntersgates:city_car", "garage", VehicleStatus.STORED, new UUID(2, id),
                null, null, -1, 1200, true, Set.of(), mileage, 47, "{}");
    }
    private String show(Vehicle v) {
        return browser.show(viewer, null, "dealer", "17 East", v, 479);
    }
    private Vehicle take(String action) {
        return browser.take(viewer, null, "dealer", action, "479", key -> "17 East");
    }

    @Test void identicalResaleReplacesTicketAndOldClickCannotConsumeTheFreshOne() {
        var earlier = stock(3, 1234);
        String previous = show(earlier);
        assertEquals(previous, show(earlier));
        var replacement = stock(3, 1234);
        assertEquals(earlier, replacement);
        String current = show(replacement);
        assertNotEquals(previous, current);
        assertNull(take(previous));
        assertSame(replacement, take(current));
        assertNull(take(current));
    }

    @Test void neitherPriceNorRegistrationAloneAuthorizesAChangedVehicle() {
        var v = stock(3, 1234);
        String previous = show(v);
        var changed = stock(3, 1700);
        String current = show(changed);
        assertNotEquals(previous, current);
        assertTrue(current.startsWith(v.id() + ":"));
        assertTrue(current.length() <= 192);
        assertNull(take(v.id().toString()));
        assertNull(take("z".repeat(36) + ":" + v.id()));
        assertNull(take(previous));
        assertSame(changed, take(current));
    }

    @Test void visitorDealerGuildAndExactPriceAreBound() {
        var v = stock(3, 1234);
        String current = browser.show(viewer, guild, "dealer", "17 East", v, 479);
        assertNull(browser.take(guild, guild, "dealer", current, "479", g -> "17 East"));
        assertNull(browser.take(viewer, null, "dealer", current, "479", g -> "17 East"));
        assertNull(browser.take(viewer, viewer, "dealer", current, "479", g -> "17 East"));
        assertNull(browser.take(viewer, guild, "other", current, "479", g -> "17 East"));
        assertNull(browser.take(viewer, guild, "dealer", current, "478", g -> "17 East"));
        assertSame(v, browser.take(viewer, guild, "dealer", current, "479", g -> "17 East"));
    }

    @Test void closedOrMovedGarageConsumesOnlyTheAttemptedChoice() {
        var v = stock(3, 1234);
        var second = stock(4, 1234);
        String a = show(v), b = show(second);
        assertNull(browser.take(viewer, null, "dealer", a, "479", g -> null));
        assertNull(take(a));
        assertSame(second, take(b));
        String fresh = show(v);
        assertNull(browser.take(viewer, null, "dealer", fresh, "479", g -> "19 West"));
        assertNull(take(fresh));
        assertSame(v, take(show(v)));
    }

    @Test void freshSessionDoesNotRecognizeTheOldTicketEvenForTheSameRecord() {
        var v = stock(3, 1234);
        String previous = show(v);
        var reopened = new UsedVehicleSelection();
        String newTarget = reopened.show(viewer, null, "dealer", "17 East", v, 479);
        assertNull(reopened.take(viewer, null, "dealer", previous, "479", g -> "17 East"));
        assertSame(v, reopened.take(viewer, null, "dealer", newTarget, "479", g -> "17 East"));
    }

    @Test void boundedSelectionsEvictTheOldestRegistration() {
        var v = stock(3, 1234);
        String first = show(v);
        for (int id = 4; id <= 67; id++) show(stock(id, 1234));
        assertNull(take(first));
        assertSame(v, take(show(v)));
    }
}
