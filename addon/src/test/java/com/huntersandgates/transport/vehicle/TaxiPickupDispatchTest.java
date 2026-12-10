package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TaxiPickupDispatchTest {
    private final TransportState state = new TransportState();

    private Trip book(String origin, String to, ActorKind actor, Purpose purpose) {
        var route = new Route("road/" + origin + "/" + to, origin, to, Mode.TAXI, 0,
                65, 1, 9, 1, ServiceStatus.READY, "verified", List.of("cell/0/0"));
        state.register(route);
        return state.book(UUID.randomUUID(), new Actor(actor, UUID.randomUUID()), purpose, List.of(route), 0, "");
    }

    /** Exercise the original registration, ticket and retirement ledger, using
     * a finite saved-data checkpoint. No physical ride or arrival is claimed. */
    private Trip publish(Trip trip, int stuck, long generation) {
        var fleet = TaxiPickupDispatch.fleetId(trip);
        state.registerVehicle(new Vehicle(fleet, new Actor(ActorKind.PUBLIC, new UUID(0, 1)),
                "huntersgates:city_taxi", trip.origin(), VehicleStatus.STORED, UUID.randomUUID(),
                null, null, -1, 0, true, Set.of(), 0, 100, ""));
        assertTrue(state.materialize(trip.id(), fleet, 1));
        var tags = new CompoundTag();
        tags.putUUID("huntersgates_vehicle", fleet);
        tags.putUUID("huntersgates_trip", trip.id());
        tags.putLong("huntersgates_generation", generation);
        tags.putInt("huntersgates_stuck", stuck);
        var saved = new CompoundTag();
        saved.put("NeoForgeData", tags);
        state.captureVehicle(fleet, saved.toString(), 0, 100, VehicleStatus.TRAVELLING);
        return state.trip(trip.id());
    }

    private Trip retire(Trip trip, int stuck, long generation) {
        var active = publish(trip, stuck, generation);
        assertTrue(state.dematerialize(trip.id(), active.vehicle(), 2));
        return state.trip(trip.id());
    }

    @Test void emptyPickupRequiresConsecutiveNativeTicksAndCannotBorrowWaitFromAnotherView() {
        var wait = new TaxiPickupDispatch.BoardingWait();
        for (int i = 1; i < 200; i++) assertFalse(wait.observe(i, true));
        assertFalse(wait.observe(199, true));
        assertTrue(wait.observe(200, true));
        assertFalse(wait.observe(201, false));
        for (int i = 202; i < 401; i++) assertFalse(wait.observe(i, true));
        assertFalse(wait.observe(402, true));
        for (int i = 403; i < 601; i++) assertFalse(wait.observe(i, true));
        assertTrue(wait.observe(601, true));
        assertFalse(new TaxiPickupDispatch.BoardingWait().observe(602, true));
    }

    @Test void onlyDueFundedOrdinaryTicketsAtTheSameOriginCompeteForAnEmptyPickup() {
        var ready = book("apartment", "house", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var emergency = book("apartment", "clinic", ActorKind.PLAYER, Purpose.EMERGENCY);
        var free = new Route("road/free", "apartment", "park", Mode.TAXI, 0,
                25, 0, 7, 1, ServiceStatus.READY, "verified", List.of("cell/0/0"));
        state.register(free);
        var unpaid = state.book(UUID.randomUUID(), new Actor(ActorKind.CIVILIAN, UUID.randomUUID()),
                Purpose.COMMUTE, List.of(free), 0, "");
        var later = state.book(UUID.randomUUID(), new Actor(ActorKind.HUNTER, UUID.randomUUID()),
                Purpose.GATE, List.of(state.route(ready.currentRoute())), 10, "");
        assertTrue(TaxiPickupDispatch.paidPeer(state, "apartment", ready, 2));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "workshop", ready, 2));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", emergency, 2));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", unpaid, 2));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", later, 2));
        assertTrue(TaxiPickupDispatch.paidPeer(state, "apartment", later, 10));
        var active = publish(ready, 0, 1);
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", active, 2));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", ready, 2));
        state.register(state.route(later.currentRoute()).withStatus(ServiceStatus.CLOSED, "verified"));
        assertFalse(TaxiPickupDispatch.paidPeer(state, "apartment", later, 10));
    }

    @Test void emptyTaxiYieldRetainsItsOriginalPaidTripAndGivesBothWaitingPeersATurn() throws Exception {
        var active = publish(book("apartment", "restaurant", ActorKind.HUNTER, Purpose.GATE), 0, 1);
        var taxi = state.vehicle(active.vehicle());
        var one = book("apartment", "house", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var two = book("apartment", "house", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var capture = net.minecraft.nbt.TagParser.parseTag(taxi.nativeData());
        var stale = capture.copy();
        stale.getCompound("NeoForgeData").putLong("huntersgates_generation", 2);
        assertFalse(TaxiPickupDispatch.markYield(state, active, taxi, stale));
        assertFalse(stale.getCompound("NeoForgeData").contains(TaxiPickupDispatch.YIELDED));
        assertTrue(TaxiPickupDispatch.markYield(state, active, taxi, capture));
        assertEquals(taxi, state.vehicle(taxi.id()));
        assertEquals(active, state.trip(active.id()));
        state.captureVehicle(taxi.id(), capture.toString(), taxi.odometer(), taxi.condition(), taxi.status());
        assertTrue(state.dematerialize(active.id(), taxi.id(), 2));
        var held = state.trip(active.id());
        var stored = state.vehicle(taxi.id());
        assertEquals(active.actor(), held.actor());
        assertEquals(active.purpose(), held.purpose());
        assertEquals(active.refundable(), held.refundable());
        assertEquals(active.routes(), held.routes());
        assertEquals(0, held.elapsed());
        assertEquals(Status.TRAVELLING, held.status());
        assertEquals(taxi.entityId(), stored.entityId());
        assertEquals(VehicleStatus.STORED, stored.status());
        assertEquals(List.of(one, two, held), TaxiPickupDispatch.order(state, 3));
        var first = publish(one, 0, 1);
        assertEquals(List.of(two, first, held), TaxiPickupDispatch.order(state, 3));
        assertEquals(3, state.trips().stream().mapToLong(Trip::refundable).sum());
        assertEquals(0, state.revenue(0));
        var recovered = net.minecraft.nbt.TagParser.parseTag(stored.nativeData()).getCompound("NeoForgeData");
        assertTrue(recovered.getBoolean(TaxiPickupDispatch.YIELDED));
        TaxiPickupDispatch.restored(held, state.route(held.currentRoute()), stored, recovered);
        assertFalse(recovered.contains(TaxiPickupDispatch.YIELDED));
        assertEquals(1, recovered.getLong(TaxiPickupDispatch.GENERATION));
        assertTrue(state.materialize(held.id(), stored.id(), 3));
        assertEquals(held.id(), state.vehicle(taxi.id()).trip());
        assertEquals(held.actor(), state.trip(held.id()).actor());
    }

    @Test void repeatedGateTaxiCannotStarveUnservedResidentialPickupsOrReorderOtherServices() {
        var ticket = book("apartment", "restaurant", ActorKind.HUNTER, Purpose.GATE);
        var gateRoute = state.route(ticket.currentRoute()).withStatus(ServiceStatus.PROVISIONED, "verified");
        state.register(gateRoute);
        assertTrue(state.available(gateRoute));
        assertFalse(TransportState.publicPassengerRoute(gateRoute));
        var gate = retire(ticket, 1149, 155);
        var patient = book("apartment", "clinic", ActorKind.PLAYER, Purpose.EMERGENCY);
        var one = book("apartment", "house", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var other = book("workshop", "apartment", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var two = book("apartment", "house", ActorKind.CIVILIAN, Purpose.COMMUTE);
        var before = state.trips();
        var vehicles = state.vehicles();
        long revision = state.changes();
        assertEquals(List.of(one, patient, two, other, gate), TaxiPickupDispatch.order(state, 3));
        assertEquals(before, state.trips());
        assertEquals(vehicles, state.vehicles());
        assertEquals(revision, state.changes());
        assertEquals(5, state.trips().stream().mapToLong(Trip::refundable).sum());
        assertEquals(0, state.revenue(0));
        assertTrue(state.cancel(one.actor(), one.id(), 3));
        assertTrue(state.cancel(two.actor(), two.id(), 3));
        assertEquals(gate, TaxiPickupDispatch.order(state, 4).getFirst());
    }

    @Test void fewerFailedGenerationsGoFirstButOrdinaryPausesKeepTheirSlots() {
        var earlier = retire(book("a", "b", ActorKind.HUNTER, Purpose.GATE), 1001, 3);
        var paused = retire(book("a", "c", ActorKind.HUNTER, Purpose.GATE), 1, 1);
        var later = retire(book("a", "d", ActorKind.CIVILIAN, Purpose.COMMUTE), 201, 1);
        assertEquals(List.of(later, paused, earlier), TaxiPickupDispatch.order(state, 2));
    }

    @Test void onlyTheMatchingRetiredPickupStartsWithAFreshStallCounter() throws Exception {
        var trip = retire(book("a", "b", ActorKind.HUNTER, Purpose.GATE), 1149, 155);
        var vehicle = state.vehicle(TaxiPickupDispatch.fleetId(trip));
        var route = state.route(trip.currentRoute());
        var tags = net.minecraft.nbt.TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData");
        var wrong = tags.copy();
        wrong.putUUID("huntersgates_trip", UUID.randomUUID());
        TaxiPickupDispatch.restored(trip, route, vehicle, wrong);
        assertEquals(1149, wrong.getInt("huntersgates_stuck"));
        var resumed = tags.copy();
        TaxiPickupDispatch.restored(trip, route, vehicle, resumed);
        assertFalse(resumed.contains("huntersgates_stuck"));
        assertEquals(155, resumed.getLong("huntersgates_generation"));
        assertEquals(1149, tags.getInt("huntersgates_stuck"));
        assertTrue(state.materialize(trip.id(), vehicle.id(), 3));
        TaxiPickupDispatch.restored(state.trip(trip.id()), route, state.vehicle(vehicle.id()), tags);
        assertEquals(1149, tags.getInt("huntersgates_stuck"));
    }
}
