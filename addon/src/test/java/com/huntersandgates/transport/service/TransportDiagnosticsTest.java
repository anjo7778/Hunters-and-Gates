package com.huntersandgates.transport.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.service.TransportState.*;

final class TransportDiagnosticsTest {
    private static final Actor PUBLIC = new Actor(ActorKind.PUBLIC, UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static Actor actor(ActorKind kind) { return new Actor(kind, UUID.randomUUID()); }
    private static Route route(String id, Mode mode) {
        return new Route(id, "start", "end", mode, 0, 48, 9, 12, 1, ServiceStatus.READY, "original-proof", List.of("cell/0/0"));
    }
    private static Vehicle vehicle(Actor owner, String model) {
        return new Vehicle(UUID.randomUUID(), owner, model, "start", VehicleStatus.STORED, UUID.randomUUID(),
                null, null, -1, 300, true, Set.of(), 17, 99, "{original_cargo:1b}");
    }
    @Test void observingFundedTripsPreservesCanonicalBytesAndOriginalObjects() {
        var state = new TransportState();
        state.register(route("freight/road", Mode.FREIGHT_ROAD)); state.register(route("taxi/road", Mode.TAXI));
        var sender = actor(ActorKind.CIVILIAN);
        var freight = state.book(UUID.randomUUID(), sender, Purpose.FREIGHT, List.of(state.route("freight/road")), 0, "parcel-original");
        var medical = state.book(UUID.randomUUID(), actor(ActorKind.PLAYER), Purpose.EMERGENCY, List.of(state.route("taxi/road")), 0, "");
        var registered = vehicle(actor(ActorKind.PLAYER), "huntersgates:city_car");
        state.registerVehicle(registered); assertTrue(state.materialize(medical.id(), registered.id(), 0));
        var owned = state.vehicle(registered.id()); var physical = state.trip(medical.id());
        state.closeRoad("manual/cell/0/0", true); state.closeRoad("incident/" + UUID.randomUUID() + "/cell/0/0", true);
        var encoded = TransportCodec.encode(state); long revision = state.changes();
        for (int i = 0; i < 5; i++) {
            var summary = TransportDiagnostics.summarize(state);
            assertEquals(2, summary.activeTrips()); assertEquals(1, summary.physicalTrips());
            assertEquals(1, summary.freightTrips()); assertEquals(1, summary.medicalTrips());
            assertEquals(1, summary.privateVehicles()); assertEquals(2, summary.closureRecords());
            assertEquals(0, summary.brokenReferences()); assertEquals(revision, summary.revision());
            var view = TransportDiagnostics.trip(state, freight.id()).orElseThrow();
            assertEquals(9, view.refundable()); assertEquals("FREIGHT_ROAD", view.mode()); assertTrue(view.referencesPresent());
            assertFalse(view.toString().contains("parcel-original"));
        }
        assertEquals(encoded, TransportCodec.encode(state)); assertEquals(revision, state.changes());
        assertSame(freight, state.trip(freight.id())); assertSame(physical, state.trip(medical.id()));
        assertSame(owned, state.vehicle(owned.id())); assertEquals(0, state.revenue(0)); assertEquals(0, state.refund(sender));
        assertEquals("parcel-original", state.trip(freight.id()).cargo());
        assertEquals("{original_cargo:1b}", state.vehicle(owned.id()).nativeData());
    }
    @Test void sharedNativePassengerLinksAreHealthyWithoutPrivateVehicleTripPointer() {
        for (String model : List.of("huntersgates:city_bus", "mtr:light_rail_3r_rht")) {
            var state = new TransportState(); state.register(route("public/road", Mode.BUS));
            var shared = vehicle(PUBLIC, model); state.registerVehicle(shared);
            for (int i = 0; i < 2; i++) {
                var trip = state.book(UUID.randomUUID(), actor(ActorKind.CIVILIAN), Purpose.COMMUTE, List.of(state.route("public/road")), 0, "");
                assertTrue(state.materialize(trip.id(), shared.id(), 0));
                assertTrue(TransportDiagnostics.trip(state, trip.id()).orElseThrow().referencesPresent());
            }
            assertNull(state.vehicle(shared.id()).trip());
            assertEquals(0, TransportDiagnostics.summarize(state).brokenReferences());
            assertEquals(2, TransportDiagnostics.summarize(state).physicalTrips());
        }
    }
    @Test void malformedLinksAreReportedWithoutRepairingOrDroppingOriginalRecords() {
        var state = new TransportState(); state.register(route("taxi/road", Mode.TAXI));
        var registered = vehicle(PUBLIC, "huntersgates:city_car"); state.registerVehicle(registered);
        var trip = state.book(UUID.randomUUID(), actor(ActorKind.PLAYER), Purpose.PERSONAL, List.of(state.route("taxi/road")), 0, "");
        assertTrue(state.materialize(trip.id(), registered.id(), 0));
        state.vehicles.remove(registered.id()); long revision = state.changes(); var original = state.trip(trip.id());
        assertEquals(1, TransportDiagnostics.summarize(state).brokenReferences());
        assertFalse(TransportDiagnostics.trip(state, trip.id()).orElseThrow().referencesPresent());
        assertTrue(TransportDiagnostics.trip(state, UUID.randomUUID()).isEmpty());
        state.routes.clear();
        var observed = TransportDiagnostics.trip(state, trip.id()).orElseThrow();
        assertEquals("MISSING", observed.mode()); assertFalse(observed.referencesPresent());
        assertSame(original, state.trip(trip.id())); assertEquals(revision, state.changes());
        assertEquals(9, original.refundable()); assertTrue(state.routes.isEmpty()); assertTrue(state.vehicles.isEmpty());
    }
    @Test void summaryRetainsExactRentalRecoveryAndModeCountsAsImmutableCopy() {
        var state = new TransportState(); state.register(route("freight/road", Mode.FREIGHT_ROAD));
        var source = vehicle(actor(ActorKind.PLAYER), "huntersgates:delivery_van");
        var rental = new Vehicle(source.id(), source.owner(), source.model(), source.garage(), VehicleStatus.RECOVERING,
                source.entityId(), null, UUID.randomUUID(), 99, source.purchasePrice(), source.locked(), source.keys(),
                source.odometer(), source.condition(), source.nativeData());
        state.registerVehicle(rental); var summary = TransportDiagnostics.summarize(state);
        assertEquals(1, summary.rentedVehicles()); assertEquals(1, summary.recoveryVehicles());
        assertEquals(Map.of(Mode.FREIGHT_ROAD, 1), summary.routeModes());
        assertThrows(UnsupportedOperationException.class, () -> summary.routeModes().clear());
        state.register(route("taxi/road", Mode.TAXI)); assertEquals(Map.of(Mode.FREIGHT_ROAD, 1), summary.routeModes());
        assertTrue(TransportDiagnostics.summarize(new TransportState()).routeModes().isEmpty());
    }

    @Test void availabilityReportsTheFirstOriginalGuardAndEveryIndependentCondition() {
        var state = new TransportState();
        var absent = TransportDiagnostics.availability(state, "missing");
        assertEquals("missing_route", absent.get("routeFirstFailedGuard"));
        assertEquals("unobserved", absent.get("routeClosuresClear"));
        assertEquals("false", absent.get("routeAvailable"));
        state.register(route("taxi", Mode.TAXI).withStatus(ServiceStatus.CLOSED, "closed-original"));
        state.destructionProjectionReady(false);
        state.closeRoad("manual/cell/0/0", true);
        state.configure(new Options(12, false, false, false, false, false, false));
        var closed = TransportDiagnostics.availability(state, "taxi");
        assertEquals("service_status", closed.get("routeFirstFailedGuard"));
        assertEquals("false", closed.get("routeDestructionAllowed"));
        assertEquals("false", closed.get("routeClosuresClear"));
        assertEquals("true", closed.get("routeInternationalAllowed"));
        state.register(state.route("taxi").withStatus(ServiceStatus.READY, "original-ready"));
        assertEquals("destruction_projection", TransportDiagnostics.availability(state, "taxi").get("routeFirstFailedGuard"));
        state.destructionProjectionReady(true);
        assertEquals("closed_road", TransportDiagnostics.availability(state, "taxi").get("routeFirstFailedGuard"));
        state.closeRoad("manual/cell/0/0", false);
        assertEquals("true", TransportDiagnostics.availability(state, "taxi").get("routeAvailable"));
        state.register(route("international", Mode.INTERNATIONAL_RAIL));
        state.destructionProjectionReady(false);
        state.closeRoad("manual/cell/0/0", true);
        assertEquals("closed_road", TransportDiagnostics.availability(state, "international").get("routeFirstFailedGuard"));
        state.closeRoad("manual/cell/0/0", false);
        assertEquals("international_travel", TransportDiagnostics.availability(state, "international").get("routeFirstFailedGuard"));
        for (Mode mode : Mode.values()) for (ServiceStatus status : ServiceStatus.values()) {
            var original = route("mode/" + mode, mode).withStatus(status, "original-proof");
            state.register(original);
            var observed = TransportDiagnostics.availability(state, original.id());
            assertEquals(state.available(original), Boolean.parseBoolean(observed.get("routeAvailable")), mode + "/" + status);
        }
    }

    @Test void closureSamplesRetainRawIndependentOwnersAndExactOmissionsWithoutFillingCache() throws Exception {
        var state = new TransportState(); state.register(route("taxi", Mode.TAXI));
        String incident = "incident/00000000-0000-0000-0000-000000000001/cell/0/0";
        String destruction = "destruction/00000000-0000-0000-0000-000000000002/cell/0/0";
        state.closeRoad(incident, true); state.closeRoad(destruction, true);
        for (int i = 0; i < 10; i++) state.closeRoad("manual" + i + "/cell/0/0", true);
        state.closeRoad("unrelated/cell/8/8", true);
        var original = vehicle(PUBLIC, "huntersgates:city_car"); state.registerVehicle(original);
        var bytes = TransportCodec.encode(state); long revision = state.changes();
        var cache = TransportState.class.getDeclaredField("effectiveClosures"); cache.setAccessible(true);
        assertNull(cache.get(state));
        var facts = TransportDiagnostics.availability(state, "taxi");
        assertEquals("13", facts.get("routeClosureRecordCount"));
        assertEquals("12", facts.get("routeMatchingClosureRecords"));
        assertEquals("8", facts.get("routeClosureSamples"));
        assertEquals("4", facts.get("routeClosureSamplesDropped"));
        assertEquals(incident, facts.get("routeClosure0Raw"));
        assertEquals(destruction, facts.get("routeClosure1Raw"));
        for (int i = 0; i < 8; i++) assertEquals("cell/0/0", facts.get("routeClosure" + i + "Edge"));
        assertFalse(facts.containsKey("routeClosure8Raw"));
        assertFalse(facts.containsValue("unrelated/cell/8/8"));
        assertThrows(UnsupportedOperationException.class, () -> facts.put("routeAvailable", "true"));
        var registration = TransportDiagnostics.registration(state, original.id()).orElseThrow();
        assertEquals(original.entityId(), registration.entityId()); assertEquals(original.owner(), registration.owner());
        assertTrue(TransportDiagnostics.registration(state, UUID.randomUUID()).isEmpty());
        assertFalse(registration.toString().contains("original_cargo"));
        assertNull(cache.get(state)); assertEquals(bytes, TransportCodec.encode(state));
        assertEquals(revision, state.changes()); assertSame(original, state.vehicle(original.id()));
        assertEquals("{original_cargo:1b}", state.vehicle(original.id()).nativeData());
        state.closeRoad(incident, false);
        assertEquals(incident, facts.get("routeClosure0Raw"));
        assertEquals("12", facts.get("routeMatchingClosureRecords"));
    }
}
