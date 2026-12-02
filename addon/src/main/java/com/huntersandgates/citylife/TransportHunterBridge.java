package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.JourneyStage;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.mixin.CityHunterPresenceInvoker;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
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
    public static boolean materializePassenger(ServerLevel level,UUID hunterId,UUID tripId,Entity vehicle){
        var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(hunterId);
        var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(tripId);
        var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(hunterId);
        if(journey==null||journey.stage!=JourneyStage.TRAVELLING||!tripId.equals(journey.trip)||trip==null||trip.terminal()
                ||trip.actor().kind()!=TransportState.ActorKind.HUNTER||!trip.actor().id().equals(hunterId)
                ||!trip.materialized()||profile==null||profile.status!=HunterLifeStatus.ACTIVE||vehicle.isRemoved())return false;
        HunterEntity hunter=HunterCityTravel.view(level,profile,journey);
        if(hunter!=null&&hunter.getVehicle()==vehicle)return true;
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
        if(!hunter.startRiding(vehicle,true)){
            hunter.setNoAi(journey.previousNoAi);hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);return false;
        }
        journey.view=hunter.getUUID();profile.presenceEntityId=hunter.getUUID();
        CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());city.changed();SocietyServices.changed(level.getServer());return true;
    }
    public static void retirePassenger(ServerLevel level,Entity entity,UUID tripId,boolean arrived){
        if(!(entity instanceof HunterEntity hunter))return;
        var nativeData=SocietyServices.nativeData(level.getServer());var profile=HunterPresenceManager.profileFor(nativeData,hunter);
        var city=CityLifeService.state(level.getServer());var journey=profile==null||city==null?null:city.hunterJourney(profile.hunterId);
        if(journey==null||!tripId.equals(journey.trip)||journey.view!=null&&!journey.view.equals(hunter.getUUID()))return;
        hunter.stopRiding();hunter.setNoAi(journey.previousNoAi);hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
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
