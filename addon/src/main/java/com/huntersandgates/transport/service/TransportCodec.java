package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Bounded all-or-nothing transport codec. The outer native save retains any rejected original payload. */
public final class TransportCodec {
    public static final int SCHEMA = 2;
    public static final String CLOCK = "minecraft_game_seconds_v1";
    private TransportCodec() {}

    public static CompoundTag encode(TransportState state) {
        validate(state);
        CompoundTag root = new CompoundTag(); root.putInt("schema", SCHEMA); root.putString("clock",CLOCK); root.putLong("changes", state.changes);
        root.putLong("cycle", state.workCycle); root.putInt("cursor", state.cursor);
        Options o = state.options; CompoundTag options = new CompoundTag(); options.putInt("density", o.trafficDensity());
        options.putBoolean("international", o.internationalTravel()); options.putBoolean("skip", o.skipTravel());
        options.putBoolean("fuel", o.fuel()); options.putBoolean("maintenance", o.maintenance());
        options.putBoolean("licenses", o.licenses()); options.putBoolean("theft", o.theft());
        if(state.passportChecks)options.putBoolean("passports",true);
        root.put("options", options);
        ListTag routes = new ListTag();
        for (Route r : state.routes.values()) {
            CompoundTag t = new CompoundTag(); t.putString("id", r.id()); t.putString("origin", r.origin());
            t.putString("destination", r.destination()); t.putString("mode", r.mode().name()); t.putInt("country", r.country());
            t.putLong("distance", r.distance()); t.putLong("fare", r.fare()); t.putLong("duration", r.duration());
            t.putLong("interval", r.interval()); t.putString("status", r.status().name()); t.putString("proof", r.verification());
            t.put("roads", strings(r.roadEdges())); routes.add(t);
        }
        root.put("routes", routes);
        ListTag trips = new ListTag();
        for (Trip trip : state.trips.values()) {
            CompoundTag t = new CompoundTag(); t.putUUID("id", trip.id()); t.put("actor", actor(trip.actor()));
            t.putString("purpose", trip.purpose().name()); t.putString("origin", trip.origin()); t.putString("destination", trip.destination());
            t.put("routes", strings(trip.routes())); t.putInt("leg", trip.leg()); t.putString("status", trip.status().name());
            t.putLong("created", trip.createdCycle()); t.putLong("departure", trip.departureCycle()); t.putLong("last", trip.lastCycle());
            t.putLong("elapsed", trip.elapsed()); t.putLong("paid", trip.paid()); t.putLong("refund", trip.refundable());
            if (trip.vehicle() != null) t.putUUID("vehicle", trip.vehicle()); t.putString("cargo", trip.cargo());
            t.putBoolean("physical", trip.materialized()); t.putLong("completed", trip.completedCycle()); trips.add(t);
        }
        root.put("trips", trips);
        ListTag vehicles = new ListTag();
        for (Vehicle v : state.vehicles.values()) {
            CompoundTag t = new CompoundTag(); t.putUUID("id", v.id()); t.put("owner", actor(v.owner()));
            t.putString("model", v.model()); t.putString("garage", v.garage()); t.putString("status", v.status().name());
            t.putUUID("entity", v.entityId()); if (v.trip() != null) t.putUUID("trip", v.trip());
            if (v.renter() != null) t.putUUID("renter", v.renter()); t.putLong("until", v.rentalUntil());
            t.putLong("price", v.purchasePrice()); t.putBoolean("locked", v.locked());
            t.put("keys", strings(v.keys().stream().sorted().map(UUID::toString).toList()));
            t.putLong("odometer", v.odometer()); t.putInt("condition", v.condition()); t.putString("native", v.nativeData()); vehicles.add(t);
        }
        root.put("vehicles", vehicles);
        ListTag refunds = new ListTag();
        state.refunds.forEach((owner, amount) -> { CompoundTag t = new CompoundTag(); t.put("owner", actor(owner)); t.putLong("amount", amount); refunds.add(t); });
        root.put("refunds", refunds);
        ListTag revenue = new ListTag();
        state.revenue.forEach((country, amount) -> { CompoundTag t = new CompoundTag(); t.putInt("country", country); t.putLong("amount", amount); revenue.add(t); });
        root.put("revenue", revenue); root.put("closed", strings(state.closedRoadEdges.stream().sorted().toList()));
        return root;
    }

    public static TransportState decode(CompoundTag root) {
        if (integer(root, "schema") != SCHEMA) throw new IllegalArgumentException("Unsupported transport schema");
        exact(root, "schema", "clock", "changes", "cycle", "cursor", "options", "routes", "trips", "vehicles", "refunds", "revenue", "closed");
        if(!CLOCK.equals(string(root,"clock",64)))throw new IllegalArgumentException("Unsupported transport clock");
        TransportState state = new TransportState(); state.changes = number(root, "changes"); state.workCycle = number(root, "cycle"); state.cursor = integer(root, "cursor");
        CompoundTag o = compound(root, "options"); exactOptional(o,Set.of("passports"), "density", "international", "skip", "fuel", "maintenance", "licenses", "theft");
        state.passportChecks=o.contains("passports")&&bool(o,"passports");
        state.options = new Options(integer(o, "density"), bool(o, "international"), bool(o, "skip"), bool(o, "fuel"), bool(o, "maintenance"), bool(o, "licenses"), bool(o, "theft"));
        for (Tag raw : list(root, "routes", Tag.TAG_COMPOUND, TransportState.MAX_ROUTES)) {
            CompoundTag t = (CompoundTag) raw; exact(t, "id", "origin", "destination", "mode", "country", "distance", "fare", "duration", "interval", "status", "proof", "roads");
            Route route = new Route(string(t, "id", 128), string(t, "origin", 128), string(t, "destination", 128), Mode.valueOf(string(t, "mode", 32)),
                    integer(t, "country"), number(t, "distance"), number(t, "fare"), number(t, "duration"), number(t, "interval"),
                    ServiceStatus.valueOf(string(t, "status", 32)), string(t, "proof", 128), readStrings(t, "roads", 512, 128));
            if (state.routes.putIfAbsent(route.id(), route) != null) throw new IllegalArgumentException("Duplicate transport route");
        }
        for (Tag raw : list(root, "trips", Tag.TAG_COMPOUND, TransportState.MAX_TRIPS)) {
            CompoundTag t = (CompoundTag) raw;
            exactOptional(t, Set.of("vehicle"), "id", "actor", "purpose", "origin", "destination", "routes", "leg", "status", "created", "departure", "last", "elapsed", "paid", "refund", "cargo", "physical", "completed");
            Trip trip = new Trip(uuid(t, "id"), readActor(compound(t, "actor")), Purpose.valueOf(string(t, "purpose", 32)),
                    string(t, "origin", 128), string(t, "destination", 128), readStrings(t, "routes", TransportState.MAX_LEGS, 128), integer(t, "leg"),
                    Status.valueOf(string(t, "status", 32)), number(t, "created"), number(t, "departure"), number(t, "last"), number(t, "elapsed"),
                    number(t, "paid"), number(t, "refund"), optionalUuid(t, "vehicle"), string(t, "cargo", 512), bool(t, "physical"), number(t, "completed"));
            if (state.trips.putIfAbsent(trip.id(), trip) != null) throw new IllegalArgumentException("Duplicate transport trip");
        }
        for (Tag raw : list(root, "vehicles", Tag.TAG_COMPOUND, TransportState.MAX_VEHICLES)) {
            CompoundTag t = (CompoundTag) raw;
            exactOptional(t, Set.of("trip", "renter"), "id", "owner", "model", "garage", "status", "entity", "until", "price", "locked", "keys", "odometer", "condition", "native");
            List<String> keys = readStrings(t, "keys", 16, 36); Set<UUID> parsedKeys = new HashSet<>();
            for (String key : keys) if (!parsedKeys.add(UUID.fromString(key))) throw new IllegalArgumentException("Duplicate vehicle key");
            Vehicle v = new Vehicle(uuid(t, "id"), readActor(compound(t, "owner")), string(t, "model", 128), string(t, "garage", 128),
                    VehicleStatus.valueOf(string(t, "status", 32)), uuid(t, "entity"), optionalUuid(t, "trip"), optionalUuid(t, "renter"), number(t, "until"),
                    number(t, "price"), bool(t, "locked"), parsedKeys, number(t, "odometer"), integer(t, "condition"), string(t, "native", 131_072));
            if (state.vehicles.putIfAbsent(v.id(), v) != null) throw new IllegalArgumentException("Duplicate vehicle registration");
        }
        for (Tag raw : list(root, "refunds", Tag.TAG_COMPOUND, TransportState.MAX_TRIPS)) {
            CompoundTag t = (CompoundTag) raw; exact(t, "owner", "amount");
            if (state.refunds.putIfAbsent(readActor(compound(t, "owner")), number(t, "amount")) != null) throw new IllegalArgumentException("Duplicate refund owner");
        }
        for (Tag raw : list(root, "revenue", Tag.TAG_COMPOUND, 32)) {
            CompoundTag t = (CompoundTag) raw; exact(t, "country", "amount");
            if (state.revenue.putIfAbsent(integer(t, "country"), number(t, "amount")) != null) throw new IllegalArgumentException("Duplicate transport revenue");
        }
        for (String edge : readStrings(root, "closed", 16_384, 128))
            if (!state.closedRoadEdges.add(TransportState.identifier(edge))) throw new IllegalArgumentException("Duplicate road closure");
        validate(state); return state;
    }

    private static void validate(TransportState state) {
        if (state.changes < 0 || state.workCycle < -1 || state.cursor < 0 || state.cursor > state.trips.size()
                || state.routes.size() > TransportState.MAX_ROUTES || state.trips.size() > TransportState.MAX_TRIPS
                || state.vehicles.size() > TransportState.MAX_VEHICLES || state.refunds.size() > TransportState.MAX_TRIPS
                || state.revenue.size() > 32 || state.closedRoadEdges.size() > 16_384) throw new IllegalArgumentException("Transport bound exceeded");
        var active = new HashSet<Actor>(); var entities = new HashSet<UUID>();var activeClinicians=new HashSet<UUID>();
        for (Trip trip : state.trips.values()) {
            if(trip.medicalDispatch()&&!TransportState.medicalItinerary(trip.routes().stream().map(state::route).toList())
                    ||!trip.medicalDispatch()&&trip.routes().stream().anyMatch(MedicalPickup::privateRoute))
                throw new IllegalArgumentException("Invalid saved medical dispatch itinerary");
            long cost = 0, unearned = 0; String previous = trip.origin();
            for (int i = 0; i < trip.routes().size(); i++) {
                Route route = state.routes.get(trip.routes().get(i));
                if (route == null || !previous.equals(route.origin())) throw new IllegalArgumentException("Trip has disconnected service");
                previous = route.destination(); cost = Math.addExact(cost, route.fare());
                if (i >= trip.leg()) unearned = Math.addExact(unearned, route.fare());
            }
            if (!previous.equals(trip.destination()) || cost != trip.paid() || trip.elapsed() > state.route(trip.currentRoute()).duration()
                    || trip.terminal() && trip.refundable() != 0 || !trip.terminal() && trip.refundable() != unearned)
                throw new IllegalArgumentException("Invalid ticket escrow or progress");
            if (!trip.terminal() && !active.add(trip.actor())) throw new IllegalArgumentException("Duplicate active traveler");
            if(!trip.terminal()&&trip.clinician()!=null&&!activeClinicians.add(trip.clinician()))
                throw new IllegalArgumentException("Duplicated active ambulance clinician");
            if (trip.materialized()) {
                Vehicle vehicle = state.vehicles.get(trip.vehicle());
                if (vehicle == null || !TransportState.shared(vehicle) && !trip.id().equals(vehicle.trip()) || vehicle.status() != VehicleStatus.TRAVELLING)
                    throw new IllegalArgumentException("Trip and physical vehicle disagree");
            }else if(trip.vehicle()!=null){
                Vehicle vehicle=state.vehicles.get(trip.vehicle());
                if(trip.terminal()||vehicle==null||state.nativeOriginal(trip)!=vehicle
                        ||vehicle.owner().kind()!=ActorKind.PUBLIC&&!state.validOwnedReservation(trip,vehicle)
                        ||vehicle.owner().kind()==ActorKind.PUBLIC&&vehicle.renter()!=null
                        ||!TransportState.sharedRoad(vehicle)&&state.trips.values().stream()
                        .anyMatch(other->!other.id().equals(trip.id())&&!other.terminal()&&vehicle.id().equals(other.vehicle())))
                    throw new IllegalArgumentException("Invalid retained native original custody");
            }
        }
        java.util.Map<UUID,Vehicle> reservations=new java.util.HashMap<>();
        for (Vehicle vehicle : state.vehicles.values()) {
            if (!entities.add(vehicle.entityId())) throw new IllegalArgumentException("Duplicated native vehicle");
            if(TransportState.sharedRoad(vehicle)&&com.huntersandgates.transport.vehicle.RoadModelBinding.provider(vehicle.model())
                    ==com.huntersandgates.transport.vehicle.RoadModelBinding.Provider.MTS){
                var bound=state.trips.values().stream().filter(t->!t.terminal()&&vehicle.id().equals(t.vehicle())).toList();
                if(bound.size()>com.huntersandgates.transport.vehicle.RoadVehicleCatalog.passengerCapacity(vehicle.model())
                        ||!bound.isEmpty()&&bound.stream().anyMatch(t->!t.currentRoute().equals(bound.getFirst().currentRoute())
                        ||t.departureCycle()!=bound.getFirst().departureCycle()||t.elapsed()!=bound.getFirst().elapsed()))
                    throw new IllegalArgumentException("Native shared original has conflicting seat reservations");
            }
            if (vehicle.trip() != null) {
                if(reservations.putIfAbsent(vehicle.trip(),vehicle)!=null)throw new IllegalArgumentException("Duplicated vehicle reservation");
                Trip trip = state.trips.get(vehicle.trip());
                if(trip==null||trip.terminal()||!trip.materialized()&&!state.validOwnedReservation(trip,vehicle)
                        ||trip.materialized()&&!vehicle.id().equals(trip.vehicle()))throw new IllegalArgumentException("Orphan physical vehicle or private reservation");
            }
        }
        for(Trip trip:state.trips.values())if(!trip.terminal()){
            boolean owned=trip.routes().stream().anyMatch(id->id.startsWith("owned/"));
            if(owned&&!state.validOwnedReservation(trip,reservations.get(trip.id())))
                throw new IllegalArgumentException("Private ticket must retain exactly its original reserved vehicle");
        }
        state.refunds.values().forEach(TransportCodec::money);
        state.revenue.forEach((country, value) -> { if (country < 0 || country > 31) throw new IllegalArgumentException("Invalid revenue country"); money(value); });
    }
    private static void money(long value) { if (value < 0 || value > TransportState.MAX_MONEY) throw new IllegalArgumentException("Invalid transport money"); }
    private static CompoundTag actor(Actor actor) { CompoundTag t = new CompoundTag(); t.putString("kind", actor.kind().name()); t.putUUID("id", actor.id()); return t; }
    private static Actor readActor(CompoundTag t) { exact(t, "kind", "id"); return new Actor(ActorKind.valueOf(string(t, "kind", 16)), uuid(t, "id")); }
    private static ListTag strings(List<String> values) { ListTag list = new ListTag(); values.forEach(v -> list.add(StringTag.valueOf(v))); return list; }
    private static List<String> readStrings(CompoundTag t, String key, int count, int length) {
        List<String> result = new ArrayList<>();
        for (Tag raw : list(t, key, Tag.TAG_STRING, count)) { String value = raw.getAsString(); if (value.length() > length) throw new IllegalArgumentException("Oversized transport string"); result.add(value); }
        return List.copyOf(result);
    }
    private static ListTag list(CompoundTag t, String key, int element, int maximum) {
        if (!(t.get(key) instanceof ListTag list) || list.size() > maximum || !list.isEmpty() && list.getElementType() != element)
            throw new IllegalArgumentException("Invalid transport list " + key);
        return list;
    }
    private static CompoundTag compound(CompoundTag t, String key) { if (!(t.get(key) instanceof CompoundTag v)) throw new IllegalArgumentException("Missing transport compound " + key); return v; }
    private static String string(CompoundTag t, String key, int limit) { require(t, key, Tag.TAG_STRING); String value = t.getString(key); if (value.length() > limit) throw new IllegalArgumentException("Oversized transport text"); return value; }
    private static long number(CompoundTag t, String key) { require(t, key, Tag.TAG_LONG); return t.getLong(key); }
    private static int integer(CompoundTag t, String key) { require(t, key, Tag.TAG_INT); return t.getInt(key); }
    private static boolean bool(CompoundTag t, String key) { require(t, key, Tag.TAG_BYTE); int value = t.getByte(key); if (value != 0 && value != 1) throw new IllegalArgumentException("Invalid boolean"); return value == 1; }
    private static UUID uuid(CompoundTag t, String key) { if (!t.hasUUID(key)) throw new IllegalArgumentException("Invalid transport UUID"); return t.getUUID(key); }
    private static UUID optionalUuid(CompoundTag t, String key) { return t.contains(key) ? uuid(t, key) : null; }
    private static void require(CompoundTag t, String key, int type) { if (!t.contains(key, type)) throw new IllegalArgumentException("Missing typed transport field " + key); }
    private static void exact(CompoundTag t, String... fields) { exactOptional(t, Set.of(), fields); }
    private static void exactOptional(CompoundTag t, Set<String> optional, String... fields) {
        Set<String> expected = new HashSet<>(List.of(fields));
        if (!t.getAllKeys().containsAll(expected)) throw new IllegalArgumentException("Missing transport fields");
        expected.addAll(optional); if (!expected.containsAll(t.getAllKeys())) throw new IllegalArgumentException("Unknown transport fields");
    }
}
