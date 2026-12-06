package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.mtr.MTR;
import com.huntersandgates.transport.service.mixin.MtrMainAccessor;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleRidingEntity;
import org.mtr.core.operation.UpdateVehicleRidingEntities;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.servlet.OperationProcessor;
import org.mtr.core.tool.Utilities;

/** Authenticates the native riding packet before it reaches the persistent simulator. Unmanaged MTR fleets retain native behavior. */
public final class MtrTicketGuard {
    private MtrTicketGuard(){}
    public static boolean allowPacket(ServerPlayer player,String content){
        var plan=RailInfrastructureServer.planFor(player.serverLevel()).orElse(null);if(plan==null)return true;
        long vehicleId=0;
        try{
            if(content==null||content.length()>16384)return false;
            var json=Utilities.parseJson(content);long sidingId=json.get("sidingId").getAsLong();vehicleId=json.get("vehicleId").getAsLong();
            var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElse(null);if(simulator==null)return false;
            boolean managed=false;
            for(var stop:plan.stops())if(stop.depot()){
                var depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
                if(depot!=null&&depot.savedRails.stream().anyMatch(s->s.getId()==sidingId)){managed=true;break;}
            }
            if(!managed)return true;
            var array=json.getAsJsonArray("ridingEntities");if(array==null||array.size()!=1)return reject(player,vehicleId,"One authenticated passenger is required.");
            var rider=new VehicleRidingEntity(new JsonReader(array.get(0).getAsJsonObject()));
            if(!rider.uuid.equals(player.getUUID()))return reject(player,vehicleId,"A passenger cannot submit another traveler's identity.");
            if(!rider.isOnVehicle())return true;
            var siding=simulator.sidingIdMap.get(sidingId);Vehicle[] found={null};long selected=vehicleId;
            siding.iterateVehicles(v->{if(v.getId()==selected)found[0]=v;});Vehicle vehicle=found[0];
            if(vehicle==null||rider.getRidingCar()>=vehicle.vehicleExtraData.immutableVehicleCars.size()
                    ||!Double.isFinite(rider.getX())||!Double.isFinite(rider.getY())||!Double.isFinite(rider.getZ())
                    ||Math.abs(rider.getX())>16||Math.abs(rider.getY())>16||Math.abs(rider.getZ())>128
                    ||rider.isDriver()||rider.manualAccelerate()||rider.manualBrake()||rider.manualToggleDoors()||rider.manualToggleAto()||rider.getDoorOverride())
                return reject(player,vehicleId,"This public fleet accepts passenger controls only.");
            var state=TransportService.state(player.server);if(state==null)return reject(player,vehicleId,"Passenger service records are unavailable.");
            Trip trip=state.trips().stream().filter(t->!t.terminal()&&t.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID()))&&t.purpose()!=Purpose.FREIGHT).findFirst().orElse(null);
            Route route=trip==null?null:state.route(trip.currentRoute());
            if(route==null||!TransportService.nativeMode(route.mode()))return reject(player,vehicleId,"Buy a valid ticket before entering this service.");
            if(!PrivateAirService.mayBoard(state,trip,vehicleId,player.getUUID()))return reject(player,vehicleId,"This aircraft is reserved for its charter customer and named guests.");
            UUID recordId=UUID.nameUUIDFromBytes(("mtr:"+player.serverLevel().dimension().location()+":"+vehicleId).getBytes(StandardCharsets.UTF_8));
            if(trip.materialized())return recordId.equals(trip.vehicle())||reject(player,vehicleId,"This ticket is already aboard another vehicle.");
            if(!TravelBorder.permitsNewBoarding(player,state,trip))return reject(player,vehicleId,TravelBorder.denial());
            long cycle=TransportService.clock(player.server);
            var stop=plan.stop(route.origin()).orElse(null);var platform=stop==null?null:simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).findFirst().orElse(null);
            var target=plan.stop(route.destination()).orElse(null);var destination=target==null?null:simulator.platforms.stream().filter(p->p.containsPos(target.inside())&&p.containsPos(target.entrance())).findFirst().orElse(null);
            String link=route.roadEdges().stream().filter(r->r.startsWith("mtr/")).findFirst().orElse("");
            if(!state.available(route)||cycle<trip.departureCycle()||platform==null||!InfrastructureServer.isReady(player.serverLevel(),stop.id())
                    ||player.distanceToSqr(Vec3.atCenterOf(stop.boarding()))>64*64||vehicle.vehicleExtraData.getThisPlatformId()!=platform.getId()
                    ||vehicle.vehicleExtraData.getDoorMultiplier()<=0||destination==null||vehicle.vehicleExtraData.getNextPlatformId()!=destination.getId()
                    ||vehicle.vehicleExtraData.getThisRouteId()!=MtrNativeAdapter.stableId("route/"+link)&&vehicle.vehicleExtraData.getNextRouteId()!=MtrNativeAdapter.stableId("route/"+link))
                return reject(player,vehicleId,"Wait at your departure platform for the booked service's open doors.");
            if(state.vehicle(recordId)==null){
                if(state.vehicles().size()>=TransportState.MAX_VEHICLES)return reject(player,vehicleId,"The bounded fleet registry is full.");
                state.registerVehicle(new TransportState.Vehicle(recordId,new Actor(ActorKind.PUBLIC,new UUID(0,route.country()+1)),
                        "mtr:"+vehicle.vehicleExtraData.immutableVehicleCars.getFirst().getVehicleId(),stop.id(),VehicleStatus.TRAVELLING,recordId,null,null,-1,0,true,Set.of(),0,100,"mtr/"+sidingId+"/"+vehicleId));
            }
            if(!state.materialize(trip.id(),recordId,cycle))return reject(player,vehicleId,"The ticket could not be reserved for this vehicle.");
            SocietyServices.changed(player.server);return true;
        }catch(RuntimeException malformed){return reject(player,vehicleId,"Invalid native passenger request.");}
    }
    private static boolean reject(ServerPlayer player,long vehicleId,String reason){
        var plan=RailInfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElse(null);
        Vehicle vehicle=plan==null||simulator==null?null:MtrJourneyServer.fleet(simulator,plan).get(vehicleId);
        boolean registered=MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID());
        boolean matching=registered&&vehicle!=null&&simulator.isRiding(player.getUUID(),vehicleId);
        // Never revoke a different existing native passenger or overwrite its
        // movement flags because a stale/foreign vehicle packet was rejected.
        if(!registered||matching){
            boolean relocated=false;
            if(matching&&vehicle!=null){
                if(vehicle.vehicleExtraData.getDoorMultiplier()>0){
                    var platform=simulator.platformIdMap.get(vehicle.vehicleExtraData.getThisPlatformId());
                    if(platform!=null)for(var stop:plan.stops())if(!stop.depot()
                            &&platform.containsPos(stop.inside())&&platform.containsPos(stop.entrance())
                            &&player.distanceToSqr(Vec3.atCenterOf(stop.boarding()))<=64*64){
                        relocated=exit(player,vehicle,stop);break;
                    }
                }
                if(!relocated){
                    var update=new UpdateVehicleRidingEntities(vehicle.vehicleExtraData.getSidingId(),vehicle.getId());
                    update.add(new VehicleRidingEntity(player.getUUID(),-1,0,0,0,false,false,false,false,false,false,false));
                    MTR.sendMessageC2S(OperationProcessor.UPDATE_RIDING_ENTITIES,player.server,player.serverLevel(),update,null,null);
                }
                MTR.updateRidingEntity(player,true);
            }
            TransportPassengerNetwork.rejected(player,vehicleId);
            // Clear unacknowledged client-only cabin movement through the
            // vanilla position protocol. This is the current authoritative
            // position, never a requested destination or free return journey.
            if(!relocated&&player.connection!=null)player.connection.teleport(
                    player.getX(),player.getY(),player.getZ(),player.getYRot(),player.getXRot());
        }
        player.displayClientMessage(Component.literal(reason),true);return false;
    }
    public static boolean exit(ServerPlayer player,Vehicle vehicle,RailInfrastructurePlan.Stop stop){
        var level=player.serverLevel();var p=Vec3.atBottomCenterOf(stop.boarding());
        if(!level.hasChunkAt(stop.boarding())||!InfrastructureServer.isReady(level,stop.facility().id())||!level.noCollision(new net.minecraft.world.phys.AABB(p.add(-.3,0,-.3),p.add(.3,1.8,.3))))return false;
        var update=new UpdateVehicleRidingEntities(vehicle.vehicleExtraData.getSidingId(),vehicle.getId());
        update.add(new VehicleRidingEntity(player.getUUID(),-1,0,0,0,false,false,false,false,false,false,false));
        MTR.sendMessageC2S(OperationProcessor.UPDATE_RIDING_ENTITIES,player.server,level,update,null,null);
        MTR.updateRidingEntity(player,true);TransportPassengerNetwork.disembark(player,vehicle.getId());
        player.teleportTo(level,p.x,p.y,p.z,player.getYRot(),player.getXRot());return true;
    }
}
