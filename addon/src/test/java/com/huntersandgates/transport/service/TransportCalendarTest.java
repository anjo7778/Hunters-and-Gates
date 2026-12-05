package com.huntersandgates.transport.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.transport.service.TransportState.*;
import static org.junit.jupiter.api.Assertions.*;

class TransportCalendarTest {
    private static Route route(String id, Mode mode) {
        return new Route(id, "origin", "destination", mode, 0, 128, 5, 16, 1, ServiceStatus.READY, "original fixture route", List.of());
    }

    @Test void allPublicPassengerModesAtTheSharedAdmissionSeamFollowTheirWindow() {
        var modes = Set.of(Mode.TAXI, Mode.BUS, Mode.METRO, Mode.REGIONAL_RAIL, Mode.INTERCITY_RAIL,
                Mode.INTERNATIONAL_RAIL, Mode.FERRY, Mode.FLIGHT);
        for (Mode mode : Mode.values()) for (Purpose purpose : Purpose.values())
            assertEquals(modes.contains(mode) && purpose != Purpose.EMERGENCY && purpose != Purpose.FREIGHT,
                    TransportCalendar.applies(purpose, List.of(route("original/" + mode, mode))), mode + "/" + purpose);
    }

    @Test void walkingAndOwnedCarApproachesStayUnrestrictedButCannotHideAPublicTransfer() {
        var walking = route("ownedwalk/original", Mode.WALK); var car = route("owned/original", Mode.CAR);
        assertFalse(TransportCalendar.applies(Purpose.COMMUTE, List.of(walking, car)));
        assertTrue(TransportCalendar.applies(Purpose.COMMUTE, List.of(walking, route("public/bus", Mode.BUS))));
        assertFalse(TransportCalendar.applies(Purpose.EMERGENCY, List.of(route("rescue/road", Mode.TAXI))));
        assertFalse(TransportCalendar.applies(Purpose.FREIGHT, List.of(route("native/freight", Mode.FREIGHT_ROAD))));
    }

    @Test void aSelectedSharedPassengerRouteCannotBypassTheWindowByBorrowingAPrivatePrefix() {
        for (String prefix : List.of("rescue/", "charter/", "owned/", "ownedwalk/", "unrecognized/"))
            assertTrue(TransportCalendar.applies(Purpose.PERSONAL, List.of(route(prefix + "selected", Mode.TAXI))));
        // Exclusive charters use their separate original reserve() authority; they never invoke this shared booking seam.
    }

    @Test void policyClassificationCannotMutateTheOriginalTicketClockFareOrRefundOwner() {
        var state = new TransportState(); var route = route("native/taxi", Mode.TAXI); state.register(route);
        var actor = new Actor(ActorKind.PLAYER, UUID.fromString("24bb6c7d-ddc0-4db3-a83b-b20077cfed63"));
        var trip = state.book(UUID.randomUUID(), actor, Purpose.PERSONAL, List.of(route), 57, "");
        CompoundTag before = TransportCodec.encode(state);
        for (int observation = 0; observation < 100; observation++)
            assertTrue(TransportCalendar.applies(trip.purpose(), List.of(route)));
        assertEquals(before, TransportCodec.encode(state));
        var reopened = TransportCodec.decode(before);
        assertEquals(trip, reopened.trip(trip.id()));
        assertTrue(reopened.cancel(actor, trip.id(), 58));
        assertEquals(trip.paid(), reopened.refund(actor));
        assertFalse(reopened.cancel(actor, trip.id(), 59));
        assertTrue(reopened.claimRefund(actor, trip.paid())); assertFalse(reopened.claimRefund(actor, trip.paid()));
        assertEquals("minecraft_game_seconds_v1", TransportCodec.encode(reopened).getString("clock"));
    }
}
