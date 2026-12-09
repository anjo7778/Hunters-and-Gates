package com.huntersandgates.transport.vehicle;

import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint.Decision;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint.Marker;
import com.huntersandgates.transport.service.TransportState.Vehicle;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.VehicleStatus;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;

/** Same-object reconciliation at the original native disk join, before UUID
 * and section registration. A complete Food/Society primary authorization is
 * supplied by the caller; this helper never creates or publishes an entity. */
public final class NativeRegionalVehicleCheckpoint {
    public static boolean markObserved(AutomobileEntity auto,UUID vehicle,UUID incident,long generation,UUID trip){
        if(auto==null||vehicle==null||incident==null||trip==null||generation<1
                ||!(auto.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||level.getEntity(auto.getUUID())!=auto||!NativeEntityRegistration.contains(level,auto)
                ||!auto.isAlive()||auto.isRemoved()||auto.isPassenger()||!auto.getPassengers().isEmpty()
                ||Math.abs(auto.getHSpeed())>.02||auto.getDeltaMovement().horizontalDistanceSqr()>.0004)return false;
        var data=auto.getPersistentData();
        if(!data.hasUUID(RegionalVehicleCheckpoint.VEHICLE)||!vehicle.equals(data.getUUID(RegionalVehicleCheckpoint.VEHICLE))
                ||data.getLong(RegionalVehicleCheckpoint.GENERATION)!=generation
                ||!data.hasUUID(RegionalVehicleCheckpoint.ACCIDENT)||!incident.equals(data.getUUID(RegionalVehicleCheckpoint.ACCIDENT)))return false;
        var marker=new Marker(vehicle,incident,generation,trip);
        try{
            var snapshot=AutomobilityAdapter.capture(auto);var previous=RegionalVehicleCheckpoint.marker(snapshot).orElse(null);
            if(RegionalVehicleCheckpoint.marked(snapshot)&&!marker.equals(previous))return false;
            if(!data.hasUUID(RegionalVehicleCheckpoint.TRIP)||!trip.equals(data.getUUID(RegionalVehicleCheckpoint.TRIP)))return false;
            snapshot.getCompound("NeoForgeData").put(RegionalVehicleCheckpoint.KEY,RegionalVehicleCheckpoint.encode(marker));
            if(!RegionalVehicleCheckpoint.complete(snapshot,marker))return false;
            data.put(RegionalVehicleCheckpoint.KEY,RegionalVehicleCheckpoint.encode(marker));return true;
        }catch(RuntimeException unavailable){return false;}
    }

    /** Call only for a genuine loadedFromDisk event and an independently
     * authorized original snapshot. The native manager will register the same
     * incoming object at its saved cell, even HIDDEN, without loading chunks.
     * Visibility/ticking and every physical recovery gate remain separate. */
    public static boolean reconcile(ServerLevel level,AutomobileEntity auto,Vehicle vehicle,CompoundTag saved){
        if(level==null||auto==null||vehicle==null||saved==null||auto.level()!=level||!level.getServer().isSameThread()
                ||!auto.isAlive()||auto.isRemoved()||auto.tickCount!=0||auto.isPassenger()||!auto.getPassengers().isEmpty()
                ||!auto.hitboxes.isEmpty()||!vehicle.entityId().equals(auto.getUUID())
                ||level.getEntity(auto.getUUID())!=null||!(level instanceof NativeEntitySectionsAccessor access)
                ||access.huntersgates$nativeEntitySections().isLoaded(auto.getUUID()))return false;
        var marker=RegionalVehicleCheckpoint.marker(saved).orElse(null);
        if(marker==null||!marker.vehicle().equals(vehicle.id())||!saved.hasUUID("UUID")
                ||!saved.getUUID("UUID").equals(vehicle.entityId()))return false;
        CompoundTag before;
        try{before=AutomobilityAdapter.capture(auto);}catch(RuntimeException unavailable){return false;}
        var decision=RegionalVehicleCheckpoint.decide(before,saved);
        if(decision==Decision.REFUSE)return false;
        if(decision==Decision.REPLAY){
            try{
                // Component equality was checked before this native method:
                // no front/rear onRemoved callback can drop an attachment.
                auto.load(saved.copy());
                var position=saved.getList("Pos",Tag.TAG_DOUBLE);
                if(!vehicle.entityId().equals(auto.getUUID())||auto.getX()!=position.getDouble(0)
                        ||auto.getY()!=position.getDouble(1)||auto.getZ()!=position.getDouble(2)
                        ||!marker.equals(RegionalVehicleCheckpoint.marker(AutomobilityAdapter.capture(auto)).orElse(null)))
                    throw new IllegalStateException("Original vehicle checkpoint did not restore exactly");
            }catch(RuntimeException failed){
                // The incoming body is still unpublished. Preserve its prior
                // native state on refusal rather than publishing a partial read.
                try{auto.load(before.copy());}catch(RuntimeException ignored){}
                return false;
            }
        }
        // A matching marker can be a later real entity save. Keep its exact
        // pose/components; only the independently cancelled ticket detaches.
        if(vehicle.trip()==null&&!saved.getCompound("NeoForgeData").contains(RegionalVehicleCheckpoint.TRIP))
            auto.getPersistentData().remove(RegionalVehicleCheckpoint.TRIP);
        AutomobilityAdapter.halt(auto);return true;
    }
    /** A failed final primary write can leave the cancelled live vehicle's
     * original detached snapshot ahead of its body's old trip tag. Preserve
     * that one snapshot on visibility/unload; this is not detach authority. */
    public static boolean retainsDetachedSnapshot(AutomobileEntity auto,Vehicle vehicle){
        if(auto==null||vehicle==null||vehicle.owner().kind()!=ActorKind.PUBLIC||vehicle.renter()!=null
                ||vehicle.status()!=VehicleStatus.PARKED||vehicle.trip()!=null||!vehicle.entityId().equals(auto.getUUID())
                ||!auto.getPersistentData().hasUUID(RegionalVehicleCheckpoint.TRIP))return false;
        try{
            var snapshot=TagParser.parseTag(vehicle.nativeData());var data=snapshot.getCompound("NeoForgeData");
            return !data.contains(RegionalVehicleCheckpoint.TRIP)
                    &&RegionalVehicleCheckpoint.decide(AutomobilityAdapter.capture(auto),snapshot)==Decision.RETAIN;
        }catch(RuntimeException|com.mojang.brigadier.exceptions.CommandSyntaxException malformed){return false;}
    }
    /** The original ticket is detached from this actual body only after the
     * caller independently verified the exact cancelled primary checkpoint. */
    public static boolean detachCancelled(ServerLevel level,AutomobileEntity auto,Vehicle vehicle,CompoundTag saved){
        if(level==null||auto==null||vehicle==null||saved==null||auto.level()!=level||!level.getServer().isSameThread()
                ||vehicle.owner().kind()!=ActorKind.PUBLIC||vehicle.renter()!=null||vehicle.status()!=VehicleStatus.PARKED
                ||vehicle.trip()!=null||!vehicle.entityId().equals(auto.getUUID())||level.getEntity(auto.getUUID())!=auto
                ||!NativeEntityRegistration.contains(level,auto)||!auto.isAlive()||auto.isRemoved()
                ||auto.isPassenger()||!auto.getPassengers().isEmpty()
                ||Math.abs(auto.getHSpeed())>.02||auto.getDeltaMovement().horizontalDistanceSqr()>.0004
                ||saved.getCompound("NeoForgeData").contains(RegionalVehicleCheckpoint.TRIP))return false;
        try{
            if(!saved.equals(TagParser.parseTag(vehicle.nativeData()))
                    ||RegionalVehicleCheckpoint.decide(AutomobilityAdapter.capture(auto),saved)!=Decision.RETAIN)return false;
            auto.getPersistentData().remove(RegionalVehicleCheckpoint.TRIP);return true;
        }catch(RuntimeException|com.mojang.brigadier.exceptions.CommandSyntaxException malformed){return false;}
    }
    private NativeRegionalVehicleCheckpoint(){}
}
