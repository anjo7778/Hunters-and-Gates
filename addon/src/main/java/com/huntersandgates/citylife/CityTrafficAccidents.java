package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Optional native engine adapter. Collision observation never rolls a random accident or damages a car. */
public final class CityTrafficAccidents {
    private CityTrafficAccidents() {}

    /** Strict native freight dispatch evidence after the original road owner
     * stopped and detached the cancelled ticket. Empty public cars alone are
     * insufficient: the original Food owner must independently retain the
     * same saved regional cargo/incident/generation custody. */
    static boolean nativeRegionalCargoStopped(ServerLevel level,CityLifeState state,Incident incident){
        if(!NativeRoadsidePolice.unassigned(state,incident))return false;
        var id=NativeRoadsidePolice.vehicle(incident);var transport=TransportService.state(level.getServer());
        var vehicle=transport==null?null:transport.vehicle(id);
        if(vehicle==null||vehicle.owner().kind()!=TransportState.ActorKind.PUBLIC||vehicle.renter()!=null
                ||vehicle.trip()!=null||vehicle.status()!=TransportState.VehicleStatus.PARKED||!transport.passengers(id).isEmpty()
                ||!(level.getEntity(vehicle.entityId()) instanceof AutomobileEntity body)||!body.isAlive()||body.isRemoved()
                ||!body.getPassengers().isEmpty()||body.isPassenger()||Math.abs(body.getHSpeed())>.02
                ||body.getDeltaMovement().horizontalDistanceSqr()>.0004
                ||!body.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!id.equals(body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                ||!body.getPersistentData().hasUUID(CityDisasterService.ACCIDENT)
                ||!incident.id.equals(body.getPersistentData().getUUID(CityDisasterService.ACCIDENT)))return false;
        long generation=body.getPersistentData().getLong("huntersgates_generation");
        return generation>0&&com.huntersandgates.food.NativeRegionalFoodFreight.hasRecoveryCustody(level,id,incident.id,generation);
    }

    public static void observed(Entity raw, double measuredSpeed) {
        if (!(raw instanceof AutomobileEntity body) || !(body.level() instanceof ServerLevel level)
                || measuredSpeed < .25 || !body.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)) return;
        UUID id = body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG);
        var transport = TransportService.state(level.getServer()); var registration = transport == null ? null : transport.vehicle(id);
        if (registration == null || !body.getUUID().equals(registration.entityId())) return;
        long previous = body.getPersistentData().getLong(CityDisasterService.ACCIDENT_TICK);
        if (body.getPersistentData().hasUUID(CityDisasterService.ACCIDENT) && level.getGameTime() - previous < 200) return;
        if (CityDisasterService.observedRoadAccident(level, body, id) != null) AutomobilityAdapter.halt(body);
    }

    static void advance(ServerLevel level, CityLifeState state, Incident incident) {
        NativeVehicle observed = observeVehicle(level, incident);
        if (observed == null || resolveCleared(level, state, incident, observed)) return;
        UUID id = observed.id();
        var transport = observed.transport(); var vehicle = observed.vehicle();
        Entity body = observed.body();
        if (body instanceof AutomobileEntity automobile && automobile.getPassengers().stream().noneMatch(e -> e instanceof net.minecraft.server.level.ServerPlayer)) {
            AutomobilityAdapter.halt(automobile);
        }
        if (vehicle.owner().kind() == TransportState.ActorKind.PUBLIC) {
            com.huntersandgates.transport.vehicle.RoadTrafficServer.preparePublicIncidentRecovery(level, id, incident.id);
            vehicle = transport.vehicle(id);
        } else if (vehicle.owner().kind() != TransportState.ActorKind.PLAYER) {
            com.huntersandgates.transport.vehicle.RoadTrafficServer.prepareNpcIncidentRecovery(level, id, incident.id);
            vehicle = transport.vehicle(id);
        }
        // A player owner always retains explicit pickup/fare confirmation. NPC
        // owners use their own accounts; public service recovery additionally
        // requires an attending responder and a conserved city-to-workshop fee.
        if (body == null || vehicle.owner().kind() == TransportState.ActorKind.PLAYER
                || vehicle.trip() != null || !body.getPassengers().isEmpty()
                || vehicle.status() != TransportState.VehicleStatus.PARKED && vehicle.status() != TransportState.VehicleStatus.RENTED) return;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (plan == null) return;
        for (var destination : plan.facilities().stream()
                .filter(f -> Set.of(FacilityKind.GARAGE, FacilityKind.PARKING, FacilityKind.SERVICE_AREA).contains(f.kind())
                        && f.countryId() == incident.country && f.cityId() == incident.city
                        && InfrastructureServer.isReady(level, f.id()))
                .sorted(Comparator.comparingDouble(f -> f.entrance().distSqr(body.blockPosition())))
                .limit(8).toList()) {
            var quote = VehicleRecoveryService.quoteIncidentRecovery(level, vehicle.owner(), id, destination.id(), incident.id);
            if (quote.available() && VehicleRecoveryService.requestIncidentRecovery(level, vehicle.owner(), id,
                    destination.id(), incident.id, quote.fare()).ok()) return;
        }
    }

    /** Observe completed clearance without starting any response or recovery work. */
    static void observeCleared(ServerLevel level, CityLifeState state, Incident incident) {
        NativeVehicle observed = observeVehicle(level, incident);
        if (observed != null) resolveCleared(level, state, incident, observed);
    }

    private record NativeVehicle(UUID id, TransportState transport, TransportState.Vehicle vehicle, Entity body) {}

    private static NativeVehicle observeVehicle(ServerLevel level, Incident incident) {
        if (!incident.source.startsWith("native-vehicle:")) return null;
        UUID id;
        try { id = UUID.fromString(incident.source.substring("native-vehicle:".length())); }
        catch (IllegalArgumentException unreadable) { return null; }
        var transport = TransportService.state(level.getServer()); var vehicle = transport == null ? null : transport.vehicle(id);
        if (vehicle == null) return null; // Preserve an inconsistent record for inspection rather than declaring success.
        return new NativeVehicle(id, transport, vehicle, level.getEntity(vehicle.entityId()));
    }

    private static boolean resolveCleared(ServerLevel level, CityLifeState state, Incident incident, NativeVehicle observed) {
        var vehicle = observed.vehicle(); Entity body = observed.body();
        if (vehicle.status() == TransportState.VehicleStatus.STORED && body == null && storedOriginal(vehicle)) {
            CityDisasterService.resolve(level, state, incident); return true;
        }
        if (body instanceof AutomobileEntity driven && driven.getControllingPassenger() != null
                && body.position().subtract(new Vec3(incident.position.x() + .5, incident.position.y(), incident.position.z() + .5)).horizontalDistanceSqr() > 16 * 16) {
            // A real driver may clear the road under their own control; the vehicle was actually observed elsewhere.
            CityDisasterService.resolve(level, state, incident); return true;
        }
        return false;
    }

    private static boolean storedOriginal(TransportState.Vehicle vehicle) {
        try {
            var nativeBody = net.minecraft.nbt.TagParser.parseTag(vehicle.nativeData());
            var identity = nativeBody.getCompound("NeoForgeData");
            return nativeBody.hasUUID("UUID") && vehicle.entityId().equals(nativeBody.getUUID("UUID"))
                    && identity.hasUUID(AutomobilityAdapter.VEHICLE_TAG) && vehicle.id().equals(identity.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    && identity.getLong("huntersgates_generation") >= 1;
        } catch (Exception malformed) { return false; }
    }
}
