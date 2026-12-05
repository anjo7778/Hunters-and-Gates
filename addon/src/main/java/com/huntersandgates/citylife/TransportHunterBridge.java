package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.JourneyStage;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.mixin.CityHunterPresenceInvoker;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.VehicleSeats;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Physical adapter used by the selected vehicle engine; no replacement Hunter entity or identity. */
public final class TransportHunterBridge {
    private TransportHunterBridge() {}
    public static boolean assignmentActive(MinecraftServer server,UUID tripId){
        var transport=TransportService.state(server);var trip=transport==null?null:transport.trip(tripId);
        if(trip==null||trip.terminal()||trip.actor().kind()!=TransportState.ActorKind.HUNTER)return false;
        var city=CityLifeService.state(server);var journey=city==null?null:city.hunterJourney(trip.actor().id());
        var profile=SocietyServices.nativeData(server).getHunterProfile(trip.actor().id());
        return journey!=null&&!journey.terminal()&&tripId.equals(journey.trip)&&profile!=null
                &&profile.status==HunterLifeStatus.ACTIVE&&HunterCityTravel.operationActive(server.overworld(),profile,journey,city);
    }
    /** No mount or teleport: the native identity walks from its saved position to the real platform. */
    public static HunterEntity prepareTransitPassenger(ServerLevel level,UUID hunterId,UUID tripId,BlockPos boarding){
        var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(hunterId);
        var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(tripId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        if(journey==null||journey.stage!=JourneyStage.TRAVELLING||!tripId.equals(journey.trip)
                ||trip==null||trip.terminal()||trip.actor().kind()!=TransportState.ActorKind.HUNTER||!trip.actor().id().equals(hunterId)
                ||profile==null||profile.status!=HunterLifeStatus.ACTIVE||boarding==null||!level.hasChunkAt(boarding)
                ||!assignmentActive(level.getServer(),tripId))return null;
        HunterEntity hunter=HunterCityTravel.view(level,profile,journey);
        if(hunter==null){
            Vec3 position=new Vec3(profile.presenceX,profile.presenceY,profile.presenceZ);
            if(!HunterCityTravel.nearPlayer(level,position,96))return null;
            Vec3 spawn=HunterCityTravel.safeExit(level,position);if(spawn==null)return null;
            hunter=HunterCityTravel.spawn(level,profile,journey,spawn);if(hunter==null)return null;
        }
        String marker=AutomobilityAdapter.TRIP_TAG;
        if(hunter.getPersistentData().hasUUID(marker)&&!tripId.equals(hunter.getPersistentData().getUUID(marker)))return null;
        hunter.getPersistentData().putUUID(marker,tripId);
        if(!hunter.isPassenger())HunterCityTravel.navigateTransit(level,hunter,boarding);
        CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());city.changed();SocietyServices.changed(level.getServer());return hunter;
    }
    public static HunterEntity transitBody(ServerLevel level,UUID hunterId){
        var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(hunterId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        return profile==null?null:HunterCityTravel.view(level,profile,journey);
    }
    public static void interruptedTransit(ServerLevel level,UUID hunterId,UUID tripId,Vec3 position){
        interruptedTransit(level,hunterId,tripId,position,Entity::stopRiding);
    }
    public static <E extends Entity> void interruptedTransit(ServerLevel level,UUID hunterId,UUID tripId,Vec3 position,
                                                              E vehicle,VehicleSeats<E> seats){
        interruptedTransit(level,hunterId,tripId,position,actor -> seats.dismount(vehicle,actor));
    }
    private static void interruptedTransit(ServerLevel level,UUID hunterId,UUID tripId,Vec3 position,
                                          java.util.function.Consumer<Entity> dismount){
        var city=CityLifeService.state(level.getServer());var previous=city==null?null:city.hunterJourney(hunterId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        var ticket=TransportService.trip(level.getServer(),tripId);
        if(previous==null||profile==null||!tripId.equals(previous.trip)||ticket==null||!ticket.terminal()
                ||ticket.actor().kind()!=TransportState.ActorKind.HUNTER||!ticket.actor().id().equals(hunterId))return;
        HunterEntity body=HunterCityTravel.view(level,profile,previous);
        if(position==null)position=body!=null?body.position():new Vec3(profile.presenceX,profile.presenceY,profile.presenceZ);
        if(body!=null){dismount.accept(body);if(body.isPassenger())return;
            body.setNoAi(previous.previousNoAi);body.getNavigation().stop();
            body.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);CityHunterPresenceInvoker.hg$save(profile,body,level.getGameTime());}
        HunterCityTravel.anchor(profile,position,previous.previousGroup,level.getGameTime());
        var origin=CityLifeService.nearestTransitEntrance(level,position);
        var resumed=new CityLifeState.HunterJourney(hunterId,previous.operation,previous.kind,origin==null?previous.origin:origin.id(),
                previous.destination,previous.target,previous.createdCycle);
        resumed.view=previous.view;resumed.previousGroup=previous.previousGroup;resumed.previousNoAi=previous.previousNoAi;
        resumed.changedCycle=CityLifeService.cycle(level.getServer());resumed.nextAttemptTick=level.getGameTime()+200;
        double distance=origin==null?0:position.distanceTo(Vec3.atBottomCenterOf(origin.entrance()));
        resumed.walkDueCycle=TransportService.clock(level.getServer())+Math.max(1,(long)Math.ceil(distance/4));
        city.hunterJourneys.put(hunterId,resumed);city.changed();SocietyServices.changed(level.getServer());
    }
    /** Keep native profile and view ownership while MTR supplies actual travel. */
    public static HunterEntity nativeTransitPosition(ServerLevel level,UUID hunterId,UUID tripId,Vec3 position,boolean observed,boolean arrived){
        var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(hunterId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        var transport=TransportService.state(level.getServer());var ticket=transport==null?null:transport.trip(tripId);
        if(journey==null||profile==null||profile.status!=HunterLifeStatus.ACTIVE||!tripId.equals(journey.trip)
                ||ticket==null||ticket.actor().kind()!=TransportState.ActorKind.HUNTER||!ticket.actor().id().equals(hunterId)
                ||ticket.terminal()&&!arrived)return null;
        HunterEntity hunter=HunterCityTravel.view(level,profile,journey);
        if(!arrived&&!observed){
            if(hunter!=null){com.huntersandgates.transport.service.MtrNpcPassengers.restore(hunter);
                CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());CityHunterPresenceInvoker.hg$discard(level,hunter);
                profile.presenceEntityId=null;hunter=null;}
        }else if(hunter==null&&observed&&level.hasChunkAt(BlockPos.containing(position))
                &&level.noCollision(new net.minecraft.world.phys.AABB(position.x-.4,position.y,position.z-.4,position.x+.4,position.y+2,position.z+.4))){
            hunter=HunterCityTravel.spawn(level,profile,journey,position);
        }
        HunterCityTravel.anchor(profile,position,journey.previousGroup,level.getGameTime());
        if(hunter!=null){hunter.moveTo(position.x,position.y,position.z,hunter.getYRot(),hunter.getXRot());
            if(arrived&&ticket.terminal())hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
            else hunter.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,tripId);
            journey.view=hunter.getUUID();profile.presenceEntityId=hunter.getUUID();
            CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());}
        city.changed();SocietyServices.changed(level.getServer());return hunter;
    }
    public static boolean materializePassenger(ServerLevel level,UUID hunterId,UUID tripId,Entity vehicle){
        return materializePassenger(level,hunterId,tripId,vehicle,VehicleSeats.DIRECT);
    }
    public static <E extends Entity> boolean materializePassenger(ServerLevel level,UUID hunterId,UUID tripId,
                                                                  E vehicle,VehicleSeats<E> seats){
        var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(hunterId);
        var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(tripId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        if(journey==null||journey.stage!=JourneyStage.TRAVELLING||!tripId.equals(journey.trip)||trip==null||trip.terminal()
                ||trip.actor().kind()!=TransportState.ActorKind.HUNTER||!trip.actor().id().equals(hunterId)
                ||!trip.materialized()||profile==null||profile.status!=HunterLifeStatus.ACTIVE||vehicle.isRemoved())return false;
        HunterEntity hunter=HunterCityTravel.view(level,profile,journey);
        if(hunter!=null&&seats.hasOccupant(vehicle,hunter))return true;
        if(hunter!=null&&hunter.isPassenger())return false;
        if(hunter==null){
            Vec3 spawn=HunterCityTravel.safeExit(level,vehicle.position());if(spawn==null)return false;
            hunter=HunterCityTravel.spawn(level,profile,journey,spawn);if(hunter==null)return false;
        }
        hunter.setNoAi(false);hunter.setTarget(null);
        if(hunter.distanceToSqr(vehicle)>36){
            HunterCityTravel.navigate(level,hunter,vehicle.position());
            CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());return false;
        }
        hunter.getNavigation().stop();hunter.setNoAi(true);
        hunter.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,tripId);
        if(!seats.board(vehicle,hunter)){
            hunter.setNoAi(journey.previousNoAi);hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);return false;
        }
        journey.view=hunter.getUUID();profile.presenceEntityId=hunter.getUUID();
        CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());city.changed();SocietyServices.changed(level.getServer());return true;
    }
    public static void retirePassenger(ServerLevel level,Entity entity,UUID tripId,boolean arrived){
        if(!(entity instanceof HunterEntity))return;
        retirePassenger(level,entity,tripId,arrived,entity.getVehicle(),VehicleSeats.DIRECT);
    }
    public static <E extends Entity> void retirePassenger(ServerLevel level,Entity entity,UUID tripId,boolean arrived,
                                                         E vehicle,VehicleSeats<E> seats){
        if(!(entity instanceof HunterEntity hunter))return;
        var nativeData=SocietyServices.nativeData(level.getServer());var profile=HunterPresenceManager.profileFor(nativeData,hunter);
        var city=CityLifeService.state(level.getServer());var journey=profile==null||city==null?null:city.hunterJourney(profile.hunterId);
        if(journey==null||!tripId.equals(journey.trip)||journey.view!=null&&!journey.view.equals(hunter.getUUID()))return;
        if(vehicle!=null)seats.dismount(vehicle,hunter);
        if(hunter.isPassenger())return;
        hunter.setNoAi(journey.previousNoAi);hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
        journey.view=hunter.getUUID();
        if(arrived){
            var destination=InfrastructureServer.facility(level,journey.destination).orElse(null);
            Vec3 exit=HunterCityTravel.safeExit(level,destination==null?hunter.position():Vec3.atBottomCenterOf(destination.entrance()));
            if(exit!=null)hunter.moveTo(exit.x,exit.y,exit.z,hunter.getYRot(),hunter.getXRot());
            profile.presenceEntityId=hunter.getUUID();profile.presenceAnchored=true;
            CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());
        }else{
            CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());
            CityHunterPresenceInvoker.hg$discard(level,hunter);
            profile.presenceEntityId=null; // The same view UUID remains in the persisted journey until rematerialization.
        }
        city.changed();nativeData.setDirty();
    }
    public static boolean mayAdvanceOffscreen(MinecraftServer server,UUID tripId){
        var transport=TransportService.state(server);var trip=transport==null?null:transport.trip(tripId);
        if(trip==null||trip.actor().kind()!=TransportState.ActorKind.HUNTER)return true;
        if(transport.options().trafficDensity()==0)return true;
        var city=CityLifeService.state(server);var journey=city==null?null:city.hunterJourney(trip.actor().id());
        if(journey==null||!tripId.equals(journey.trip))return true;
        var profile=SocietyServices.nativeData(server).getHunterProfile(trip.actor().id());
        if(profile==null)return false;
        HunterEntity view=HunterCityTravel.view(server.overworld(),profile,journey);
        Vec3 position=view==null?new Vec3(profile.presenceX,profile.presenceY,profile.presenceZ):view.position();
        if(view==null&&trip.elapsed()>0)position=TransportService.currentRoadPosition(server,tripId).orElse(position);
        return !HunterCityTravel.nearPlayer(server.overworld(),position,96);
    }
}
