package com.huntersandgates.transport.service;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Reads the original ledger on its owning thread; no admission, lazy cache or mutation. */
public final class TransportDiagnostics {
    public static final int MAX_CLOSURE_SAMPLES = 8;
    private TransportDiagnostics() {}
    public record Summary(long revision, int routes, int readyRoutes, int trips, int activeTrips,
                          int physicalTrips, int freightTrips, int medicalTrips, int disruptedTrips,
                          int vehicles, int privateVehicles, int rentedVehicles, int recoveryVehicles,
                          int closureRecords, int brokenReferences, Map<TransportState.Mode, Integer> routeModes) {
        public Summary {
            var copy = new EnumMap<TransportState.Mode, Integer>(TransportState.Mode.class);
            copy.putAll(routeModes); routeModes = Collections.unmodifiableMap(copy);
        }
    }
    public record TripView(UUID id, TransportState.ActorKind actor, TransportState.Purpose purpose,
                           TransportState.Status status, String origin, String destination, String route,
                           String mode, boolean materialized, boolean medical, long refundable,
                           UUID vehicle, boolean referencesPresent) {}
    public record RegistrationView(UUID id, UUID entityId, TransportState.Actor owner,
                                   TransportState.VehicleStatus status, String model, String garage,
                                   UUID trip, UUID renter) {}

    public static Optional<RegistrationView> registration(TransportState state, UUID id) {
        var vehicle = state.vehicle(id);
        return vehicle == null ? Optional.empty() : Optional.of(new RegistrationView(vehicle.id(), vehicle.entityId(),
                vehicle.owner(), vehicle.status(), vehicle.model(), vehicle.garage(), vehicle.trip(), vehicle.renter()));
    }

    /** Mirrors available's guard order without filling its effective-closure cache. */
    public static Map<String, String> availability(TransportState state, String routeId) {
        var route = state.route(routeId);
        var facts = new LinkedHashMap<String, String>();
        facts.put("routeId", routeId == null ? "none" : routeId);
        facts.put("routePresent", Boolean.toString(route != null));
        facts.put("routeMode", route == null ? "unobserved" : route.mode().name());
        facts.put("routeStatus", route == null ? "unobserved" : route.status().name());
        facts.put("routeDestructionProjectionReady", Boolean.toString(state.destructionProjectionReady()));
        facts.put("routeInternationalTravelEnabled", Boolean.toString(state.options().internationalTravel()));
        facts.put("routeEdgeCount", Integer.toString(route == null ? 0 : route.roadEdges().size()));
        facts.put("routeClosureRecordCount", Integer.toString(state.closedRoadEdges.size()));
        var edges = route == null ? java.util.Set.<String>of() : new HashSet<>(route.roadEdges());
        int matched = 0, retained = 0;
        for (String raw : state.closedRoadEdges) {
            int cell = raw.indexOf("cell/");
            String edge = cell < 0 ? raw : raw.substring(cell);
            if (!edges.contains(edge)) continue;
            matched++;
            if (retained < MAX_CLOSURE_SAMPLES) {
                facts.put("routeClosure" + retained + "Raw", raw);
                facts.put("routeClosure" + retained + "Edge", edge);
                retained++;
            }
        }
        facts.put("routeMatchingClosureRecords", Integer.toString(matched));
        facts.put("routeClosureSamples", Integer.toString(retained));
        facts.put("routeClosureSamplesDropped", Integer.toString(matched - retained));
        facts.put("routeClosureSampleLimit", Integer.toString(MAX_CLOSURE_SAMPLES));
        boolean status = route != null && (route.status() == TransportState.ServiceStatus.READY
                || route.status() == TransportState.ServiceStatus.PROVISIONED);
        boolean destruction = route != null && (state.destructionProjectionReady()
                || switch (route.mode()) { case CAR, TAXI, BUS, FREIGHT_ROAD -> false; default -> true; });
        boolean international = route != null && (state.options().internationalTravel()
                || route.mode() != TransportState.Mode.INTERNATIONAL_RAIL);
        facts.put("routeStatusAllowed", route == null ? "unobserved" : Boolean.toString(status));
        facts.put("routeDestructionAllowed", route == null ? "unobserved" : Boolean.toString(destruction));
        facts.put("routeClosuresClear", route == null ? "unobserved" : Boolean.toString(matched == 0));
        facts.put("routeInternationalAllowed", route == null ? "unobserved" : Boolean.toString(international));
        String first = route == null ? "missing_route" : !status ? "service_status"
                : !destruction ? "destruction_projection" : matched > 0 ? "closed_road"
                : !international ? "international_travel" : "none";
        facts.put("routeFirstFailedGuard", first);
        facts.put("routeAvailable", Boolean.toString(first.equals("none")));
        return Collections.unmodifiableMap(facts);
    }

    public static Summary summarize(TransportState state) {
        int ready = 0, active = 0, physical = 0, freight = 0, medical = 0, disrupted = 0, broken = 0;
        var modes = new EnumMap<TransportState.Mode, Integer>(TransportState.Mode.class);
        for (var route : state.routes.values()) {
            modes.merge(route.mode(), 1, Integer::sum);
            if (route.status() == TransportState.ServiceStatus.READY) ready++;
        }
        for (var trip : state.trips.values()) {
            if (trip.terminal()) continue;
            active++;
            if (trip.materialized()) physical++;
            if (trip.purpose() == TransportState.Purpose.FREIGHT) freight++;
            if (trip.medicalDispatch() || trip.purpose() == TransportState.Purpose.EMERGENCY) medical++;
            if (trip.status() == TransportState.Status.DISRUPTED) disrupted++;
            if (!referencesPresent(state, trip)) broken++;
        }
        int owned = 0, rented = 0, recovery = 0;
        for (var vehicle : state.vehicles.values()) {
            if (vehicle.owner().kind() == TransportState.ActorKind.PLAYER) owned++;
            if (vehicle.renter() != null) rented++;
            if (vehicle.status() == TransportState.VehicleStatus.RECOVERING
                    || vehicle.status() == TransportState.VehicleStatus.WRECKED
                    || vehicle.status() == TransportState.VehicleStatus.IMPOUNDED) recovery++;
        }
        return new Summary(state.changes(), state.routes.size(), ready, state.trips.size(), active,
                physical, freight, medical, disrupted, state.vehicles.size(), owned, rented, recovery,
                state.closedRoadEdges.size(), broken, modes);
    }
    public static Optional<TripView> trip(TransportState state, UUID id) {
        var trip = state.trip(id);
        if (trip == null) return Optional.empty();
        var route = state.route(trip.currentRoute());
        return Optional.of(new TripView(trip.id(), trip.actor().kind(), trip.purpose(), trip.status(),
                trip.origin(), trip.destination(), trip.currentRoute(), route == null ? "MISSING" : route.mode().name(),
                trip.materialized(), trip.medicalDispatch(), trip.refundable(), trip.vehicle(), referencesPresent(state, trip)));
    }
    private static boolean referencesPresent(TransportState state, TransportState.Trip trip) {
        if (trip.routes().stream().anyMatch(id -> state.route(id) == null)) return false;
        if (!trip.materialized()) return true;
        var vehicle = state.vehicle(trip.vehicle());
        return vehicle != null && (TransportState.shared(vehicle) || trip.id().equals(vehicle.trip()))
                && vehicle.status() == TransportState.VehicleStatus.TRAVELLING;
    }
}
