package com.huntersandgates.transport.service;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Reads the original ledger on its owning thread; no admission, lazy cache or mutation. */
public final class TransportDiagnostics {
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
