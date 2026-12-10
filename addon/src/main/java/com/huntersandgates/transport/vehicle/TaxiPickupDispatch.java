package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.service.MedicalPickup;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;

/** One physical pickup lane can publish only one taxi at a time. A repeatedly
 * retired view must not reclaim it ahead of every unserved ticket on every
 * dispatch pass. This is an ordering of the current snapshot, not a new queue. */
final class TaxiPickupDispatch {
    static final String STUCK = "huntersgates_stuck";
    static final String GENERATION = "huntersgates_generation";
    static final String YIELDED = "huntersgates_yielded_empty_pickup";
    static final int BLOCKED_LIMIT = 200;

    private TaxiPickupDispatch() {}

    static UUID fleetId(Trip trip) {
        return UUID.nameUUIDFromBytes(("fleet:" + trip.id() + ":" + trip.leg()).getBytes(StandardCharsets.UTF_8));
    }

    static boolean pickup(Trip trip, Route route) {
        return !trip.terminal() && trip.elapsed() == 0
                && (trip.actor().kind() == ActorKind.CIVILIAN || trip.actor().kind() == ActorKind.HUNTER)
                && trip.purpose() != Purpose.EMERGENCY && trip.purpose() != Purpose.FREIGHT
                // Existing tickets may use a provisioned public road. Its
                // original availability and physical admission checks still apply.
                && route != null && route.mode() == Mode.TAXI && route.id().startsWith("road/")
                && !MedicalPickup.privateRoute(route.id());
    }

    private static boolean matchingTaxi(Trip trip, Vehicle vehicle, CompoundTag tags) {
        return trip.status() == Status.TRAVELLING
                && vehicle.owner().kind() == ActorKind.PUBLIC && vehicle.model().equals("huntersgates:city_taxi")
                && vehicle.renter() == null && vehicle.id().equals(fleetId(trip))
                && tags.hasUUID(AutomobilityAdapter.VEHICLE_TAG) && vehicle.id().equals(tags.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                && tags.hasUUID(AutomobilityAdapter.TRIP_TAG) && trip.id().equals(tags.getUUID(AutomobilityAdapter.TRIP_TAG))
                && tags.getLong(GENERATION) > 0;
    }

    private static boolean stalled(Trip trip, Vehicle vehicle, CompoundTag tags) {
        return !trip.materialized() && vehicle.status() == VehicleStatus.STORED && vehicle.trip() == null
                && matchingTaxi(trip, vehicle, tags) && (tags.getInt(STUCK) >= BLOCKED_LIMIT || tags.getBoolean(YIELDED));
    }

    /** This counter belongs only to a single loaded, unboarded drive. Native
     * ticks must advance consecutively. Reload, movement or boarding resets it. */
    static final class BoardingWait {
        private int previousTick = -1, ticks;

        boolean observe(int nativeTick, boolean emptyAndStopped) {
            if (!emptyAndStopped) { ticks = 0; previousTick = -1; return false; }
            if (previousTick != nativeTick) {
                ticks = nativeTick == previousTick + 1 ? Math.min(BLOCKED_LIMIT, ticks + 1) : 1;
                previousTick = nativeTick;
            }
            return ticks >= BLOCKED_LIMIT;
        }
    }

    static boolean mayYield(TransportState state, Trip trip, Vehicle vehicle, CompoundTag tags) {
        return state.trip(trip.id()) == trip && state.vehicle(vehicle.id()) == vehicle
                && trip.materialized() && vehicle.id().equals(trip.vehicle()) && trip.id().equals(vehicle.trip())
                && vehicle.status() == VehicleStatus.TRAVELLING && pickup(trip, state.route(trip.currentRoute()))
                && matchingTaxi(trip, vehicle, tags) && state.passengers(vehicle.id()).equals(List.of(trip));
    }

    /** Mark only the captured copy after checking the same original publication. */
    static boolean markYield(TransportState state, Trip trip, Vehicle vehicle, CompoundTag capture) {
        var tags = capture.getCompound("NeoForgeData");
        if (!mayYield(state, trip, vehicle, tags)) return false;
        try {
            var stored = TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData");
            if (!matchingTaxi(trip, vehicle, stored) || stored.getLong(GENERATION) != tags.getLong(GENERATION)) return false;
        } catch (CommandSyntaxException invalid) {
            return false;
        }
        tags.putBoolean(YIELDED, true);
        return true;
    }

    static boolean paidPeer(TransportState state, String origin, Trip peer, long cycle) {
        Route route = state.route(peer.currentRoute());
        return state.trip(peer.id()) == peer && !peer.materialized() && peer.vehicle() == null
                && (peer.status() == Status.WAITING || peer.status() == Status.TRANSFER)
                && peer.departureCycle() <= cycle && peer.lastCycle() <= cycle && pickup(peer, route)
                && origin.equals(route.origin()) && state.available(route)
                && route.fare() > 0 && peer.refundable() >= route.fare();
    }

    /** Only the newly restored, unpublished view gets a fresh non-progress
     * counter. Never clear a live vehicle's obstruction or its saved escrow. */
    static void restored(Trip trip, Route route, Vehicle vehicle, CompoundTag tags) {
        if (pickup(trip, route) && stalled(trip, vehicle, tags)) {
            tags.remove(STUCK);
            tags.remove(YIELDED);
        }
    }

    private record Candidate(int slot, Trip trip, long generation) {}

    static List<Trip> order(TransportState state, long cycle) {
        var trips = new ArrayList<>(state.trips());
        var origins = new HashMap<String, List<Integer>>();
        for (int i = 0; i < trips.size(); i++) {
            var trip = trips.get(i);
            var route = state.route(trip.currentRoute());
            if (!trip.materialized() && trip.departureCycle() <= cycle && pickup(trip, route) && state.available(route))
                origins.computeIfAbsent(route.origin(), ignored -> new ArrayList<>()).add(i);
        }
        for (var slots : origins.values()) {
            if (slots.size() < 2) continue;
            var candidates = new ArrayList<Candidate>();
            for (int slot : slots) {
                var trip = trips.get(slot);
                if (trip.status() == Status.WAITING || trip.status() == Status.TRANSFER) {
                    candidates.add(new Candidate(slot, trip, 0));
                } else if (trip.status() == Status.TRAVELLING) {
                    var vehicle = state.vehicle(fleetId(trip));
                    if (vehicle == null || vehicle.nativeData().isEmpty()) continue;
                    try {
                        var tags = TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData");
                        if (stalled(trip, vehicle, tags)) candidates.add(new Candidate(slot, trip, tags.getLong(GENERATION)));
                    } catch (CommandSyntaxException invalid) {
                        // No priority change. Native restoration still decides admission.
                    }
                }
            }
            // Stable ties, and never move an unrelated service out of its slot.
            var ordered = candidates.stream().sorted(Comparator.comparingLong(Candidate::generation)).toList();
            for (int i = 0; i < candidates.size(); i++) trips.set(candidates.get(i).slot(), ordered.get(i).trip());
        }
        return trips;
    }
}
