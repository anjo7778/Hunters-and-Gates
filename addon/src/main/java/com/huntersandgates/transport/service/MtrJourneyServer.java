package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;
import org.mtr.core.simulation.Simulator;

/** Observes real native boarding and arrival. It never moves the player along a calculated substitute route. */
public final class MtrJourneyServer {
    private static final Map<ServerLevel,Map<Long,Vehicle>> FLEET_CACHE=new WeakHashMap<>();
    private MtrJourneyServer(){}
    public static boolean nativeMode(Mode mode){return switch(mode){case METRO,REGIONAL_RAIL,INTERCITY_RAIL,INTERNATIONAL_RAIL,FERRY,FLIGHT,FREIGHT_RAIL,FREIGHT_WATER,FREIGHT_AIR->true;default->false;};}
    public static TransportService.TripResult board(ServerPlayer player,TransportState state,Trip trip){
        var plan=RailInfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var route=state.route(trip.currentRoute());var stop=plan==null||route==null?null:plan.stop(route.origin()).orElse(null);
        if(stop==null||!RailInfrastructureServer.nativeReady(player.serverLevel())||!InfrastructureServer.isReady(player.serverLevel(),stop.id()))return fail("The departure facility or native timetable is still being prepared.");
        if(player.distanceToSqr(Vec3.atCenterOf(stop.boarding()))>24*24)return fail("Walk up the station stairs to the marked boarding platform.");
        if(trip.materialized())return new TransportService.TripResult(true,"Your journey is aboard the native service.",trip.id());
        return new TransportService.TripResult(true,"Ticket valid. Walk through the open vehicle doors; boarding and arrival are recorded from the native engine.",trip.id());
    }
    public static void tick(ServerLevel level){
        if(RailInfrastructureServer.planFor(level).isEmpty())return;
        var state=TransportService.state(level.getServer());if(state==null)return;
        var simulator=MtrNativeAdapter.simulator(level).orElse(null);if(simulator==null)return;
        // The native simulator remains the clock owner. Publish its last completed
        // quantum, even when no vehicle data changed, so clients stop predicting
        // after one quantum if the Minecraft server stalls.
        TransportNativeClockNetwork.publish(level,simulator.getCurrentMillis());
        var plan=RailInfrastructureServer.planFor(level).orElseThrow();long cycle=TransportService.clock(level.getServer());
        Map<Long,Vehicle> vehicles=level.getGameTime()%10==0?fleet(simulator,plan):FLEET_CACHE.getOrDefault(level,Map.of());
        FLEET_CACHE.put(level,vehicles);long before=state.changes();
        MtrNpcPassengers.tick(level,state,simulator,plan,vehicles);
        if(level.getGameTime()%10!=0){if(before!=state.changes())SocietyServices.changed(level.getServer());return;}
        for(ServerPlayer player:level.players()){
            Trip trip=state.trips().stream().filter(t->!t.terminal()&&t.actor().kind()==ActorKind.PLAYER&&t.actor().id().equals(player.getUUID())&&t.purpose()!=Purpose.FREIGHT).findFirst().orElse(null);
            if(trip==null)continue;var route=state.route(trip.currentRoute());if(route==null||!nativeMode(route.mode()))continue;
            if(trip.materialized()){
                var record=state.vehicle(trip.vehicle());if(record==null||!TransportState.shared(record))continue;
                long nativeId=nativeVehicleId(record.nativeData());Vehicle vehicle=vehicles.get(nativeId);
                if(vehicle==null||!simulator.isRiding(player.getUUID(),nativeId)){
                    state.dematerialize(trip.id(),record.id(),cycle);continue;
                }
                var destination=plan.stop(route.destination()).orElse(null);Platform platform=destination==null?null:platform(simulator,destination);
                if(NativePlatformArrival.matches(vehicle,platform)
                        &&player.distanceToSqr(Vec3.atCenterOf(destination.boarding()))<64*64
                        &&InfrastructureServer.isReady(level,destination.id())&&MtrTicketGuard.exit(player,vehicle,destination))state.arrivePhysical(trip.id(),record.id(),cycle);
            }else{
                if(!TravelBorder.permitsNewBoarding(player,state,trip))continue;
                var origin=plan.stop(route.origin()).orElse(null);Platform platform=origin==null?null:platform(simulator,origin);
                if(platform==null||!InfrastructureServer.isReady(level,origin.id())||cycle<trip.departureCycle())continue;
                for(Vehicle vehicle:vehicles.values())if(simulator.isRiding(player.getUUID(),vehicle.getId())
                        &&vehicle.vehicleExtraData.getThisPlatformId()==platform.getId()&&vehicle.vehicleExtraData.getDoorMultiplier()>0){
                    UUID id=ensureFleetRecord(level,state,route,origin,vehicle);if(id==null)break;
                    state.materialize(trip.id(),id,cycle);break;
                }
            }
        }
        PrivateAirService.advance(level,state,vehicles);
        // Native fleet records are views of MTR's authoritative IDs, not a second fleet to respawn.
        for(var v:state.vehicles())if(v.model().startsWith("mtr:")&&!vehicles.containsKey(nativeVehicleId(v.nativeData()))
                &&state.trips().stream().noneMatch(t->t.materialized()&&v.id().equals(t.vehicle()))){state.vehicles.remove(v.id());state.changed();}
        if(before!=state.changes())SocietyServices.changed(level.getServer());
    }
    public static Map<Long,Vehicle> fleet(Simulator simulator,RailInfrastructurePlan plan){
        Map<Long,Vehicle> result=new LinkedHashMap<>();
        for(var stop:plan.stops())if(stop.depot()){
            var depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
            if(depot!=null)for(var siding:depot.savedRails)siding.iterateVehicles(v->{if(result.size()<4096)result.put(v.getId(),v);});
        }
        return Map.copyOf(result);
    }
    private static Platform platform(Simulator simulator,RailInfrastructurePlan.Stop stop){return simulator.platforms.stream().filter(p->p.containsPos(stop.entrance())&&p.containsPos(stop.inside())).findFirst().orElse(null);}
    static UUID ensureFleetRecord(ServerLevel level,TransportState state,Route route,RailInfrastructurePlan.Stop origin,Vehicle vehicle){
        UUID id=UUID.nameUUIDFromBytes(("mtr:"+level.dimension().location()+":"+vehicle.getId()).getBytes(StandardCharsets.UTF_8));
        if(state.vehicle(id)==null){
            if(state.vehicles().size()>=TransportState.MAX_VEHICLES||vehicle.vehicleExtraData.immutableVehicleCars.isEmpty())return null;
            state.registerVehicle(new TransportState.Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,route.country()+1)),
                    "mtr:"+vehicle.vehicleExtraData.immutableVehicleCars.getFirst().getVehicleId(),origin.id(),VehicleStatus.TRAVELLING,
                    id,null,null,-1,0,true,Set.of(),0,100,"mtr/"+vehicle.vehicleExtraData.getSidingId()+"/"+vehicle.getId()));
        }
        return id;
    }
    static long nativeVehicleId(String reference){try{return Long.parseLong(reference.substring(reference.lastIndexOf('/')+1));}catch(RuntimeException invalid){return 0;}}
    public static void stopped(net.minecraft.server.MinecraftServer server){TransportNativeClockNetwork.stopped(server);FLEET_CACHE.keySet().removeIf(level->{if(level.getServer()!=server)return false;MtrNpcPassengers.stopped(level);return true;});}
    private static TransportService.TripResult fail(String message){return new TransportService.TripResult(false,message,null);}
}
