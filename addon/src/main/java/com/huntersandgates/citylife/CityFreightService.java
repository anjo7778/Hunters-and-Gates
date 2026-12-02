package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Exact single-stack native item escrow linked to an actual service trip; labels never stand in for cargo. */
public final class CityFreightService {
    private CityFreightService() {}
    public static Outcome send(ServerPlayer sender,String origin,String destination,UUID recipient,long maximumFare){
        var state=CityLifeService.state(sender.server);if(state==null)return CityLifeService.fail("Delivery records are unavailable.");
        if(state.parcels.size()>=512||state.parcels.values().stream().filter(p->p.sender.equals(sender.getUUID())&&p.status!=ParcelStatus.CLAIMED).count()>=16)
            return CityLifeService.fail("Collect completed deliveries before creating more parcels.");
        if(state.property(origin)==null||state.property(destination)==null||origin.equals(destination)||recipient==null||!near(sender,origin))
            return CityLifeService.fail("Use a commissioned departure terminal and another registered destination.");
        ItemStack held=sender.getMainHandItem();if(held.isEmpty())return CityLifeService.fail("Hold the exact item stack to send.");
        String item=held.save(sender.registryAccess()).toString();
        int bytes=item.getBytes(StandardCharsets.UTF_8).length;
        if(bytes>65_536||state.parcels.values().stream().mapToLong(p->p.item.getBytes(StandardCharsets.UTF_8).length).sum()+bytes>8*1024*1024)
            return CityLifeService.fail("The bounded delivery warehouse cannot store this item's component data.");
        UUID id=UUID.randomUUID();Parcel parcel=new Parcel(id,sender.getUUID(),recipient,origin,destination,item,CityLifeService.cycle(sender.server));
        var booked=TransportService.requestFreight(sender,origin,destination,id.toString(),maximumFare);
        if(!booked.ok())return CityLifeService.fail(booked.message());
        parcel.trip=booked.tripId();state.parcels.put(id,parcel);held.shrink(held.getCount());state.changed();SocietyServices.changed(sender.server);
        return CityLifeService.ok("Parcel "+id+" dispatched. Its original item and components are held once until arrival.",id.toString());
    }
    public static void advance(MinecraftServer server,CityLifeState state,long cycle,int budget){
        List<Parcel> parcels=new ArrayList<>(state.parcels.values());
        for(int work=0;work<Math.min(Math.clamp(budget,0,16),parcels.size());work++){
            if(state.parcelCursor>=parcels.size())state.parcelCursor=0;update(server,state,parcels.get(state.parcelCursor++),cycle);
        }
        boolean removed=state.parcels.entrySet().removeIf(e->e.getValue().status==ParcelStatus.CLAIMED&&cycle-e.getValue().completedCycle>30);if(removed)state.changed();
    }
    /** A visible native carrier refers to this existing exact-item escrow;
     * creating the vehicle never copies the item into another inventory. */
    public static boolean carriesParcel(MinecraftServer server,TransportState.Trip trip){
        if(trip==null||trip.terminal()||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||trip.actor().kind()!=TransportState.ActorKind.PLAYER)return false;
        var state=CityLifeService.state(server);if(state==null)return false;
        try{
            var parcel=state.parcel(UUID.fromString(trip.cargo()));
            return parcel!=null&&parcel.status==ParcelStatus.IN_TRANSIT&&parcel.recovery==null&&!parcel.item.isEmpty()
                    &&trip.id().equals(parcel.trip)&&trip.actor().id().equals(parcel.sender);
        }catch(IllegalArgumentException malformed){return false;}
    }
    /** The stopped original carrier and its exact parcel are committed in one
     * server-thread transaction. Cancellation refunds unused service, while
     * the item stays inaccessible until the matching timed tow has arrived. */
    public static boolean interruptRoadFreight(ServerLevel level,UUID vehicleId,UUID incidentId,long generation,String nativeData){
        var state=CityLifeService.state(level.getServer());var transport=TransportService.state(level.getServer());
        var incident=state==null?null:state.incident(incidentId);var vehicle=transport==null?null:transport.vehicle(vehicleId);
        if(vehicle==null||incident==null||incident.kind!=IncidentKind.ROAD_ACCIDENT||incident.nativeResolved
                ||incident.status==IncidentStatus.CLOSED||!incident.source.equals("native-vehicle:"+vehicleId)||generation<1)return false;
        var body=level.getEntity(vehicle.entityId());
        if(body==null||body.isRemoved()||!body.getPersistentData().hasUUID("huntersgates_vehicle")
                ||!vehicleId.equals(body.getPersistentData().getUUID("huntersgates_vehicle"))
                ||body.getPersistentData().getLong("huntersgates_generation")!=generation
                ||!body.getPersistentData().hasUUID(CityDisasterService.ACCIDENT)
                ||!incidentId.equals(body.getPersistentData().getUUID(CityDisasterService.ACCIDENT)))return false;
        var tickets=transport.passengers(vehicleId);if(tickets.size()!=1||!carriesParcel(level.getServer(),tickets.getFirst()))return false;
        var parcel=state.parcel(UUID.fromString(tickets.getFirst().cargo()));
        var attachment=new ParcelRecovery(vehicleId,incidentId,generation);
        if(!transport.interruptPhysicalPublicFreight(vehicleId,TransportService.clock(level.getServer()),nativeData))return false;
        parcel.recovery=attachment;state.changed();SocietyServices.changed(level.getServer());return true;
    }
    private static void update(MinecraftServer server,CityLifeState state,Parcel parcel,long cycle){
        if(parcel.status!=ParcelStatus.IN_TRANSIT)return;
        var trip=TransportService.trip(server,parcel.trip);
        if(trip==null||!trip.cargo().equals(parcel.id.toString())||!trip.actor().id().equals(parcel.sender)||trip.purpose()!=TransportState.Purpose.FREIGHT)return;
        if(trip.status()==TransportState.Status.ARRIVED){parcel.status=ParcelStatus.READY;parcel.completedCycle=cycle;state.changed();}
        else if(trip.status()==TransportState.Status.CANCELLED){
            if(parcel.recovery!=null){
                if(!net.neoforged.fml.ModList.get().isLoaded("automobility"))return;
                var recovery=parcel.recovery;
                var destination=VehicleRecoveryService.completedIncidentDestination(server.overworld(),recovery.vehicle(),recovery.incident(),recovery.generation());
                if(destination.isEmpty()||state.property(destination.get())==null)return;
                parcel.returnFacility=destination.get();
            }
            parcel.status=ParcelStatus.RETURNED;parcel.completedCycle=cycle;state.changed();
        }
    }
    public static Outcome claim(ServerPlayer actor,UUID id){
        var state=CityLifeService.state(actor.server);var parcel=state==null?null:state.parcel(id);
        if(parcel==null)return CityLifeService.fail("Parcel not found.");
        update(actor.server,state,parcel,CityLifeService.cycle(actor.server));
        UUID recipient=parcel.status==ParcelStatus.RETURNED?parcel.sender:parcel.recipient;
        String terminal=parcel.collectionFacility();
        if(parcel.recovering())return CityLifeService.fail("The original parcel remains with its interrupted carrier. Collect it at the recorded recovery terminal after the timed tow arrives.");
        if((parcel.status!=ParcelStatus.READY&&parcel.status!=ParcelStatus.RETURNED)||!recipient.equals(actor.getUUID())||!near(actor,terminal))
            return CityLifeService.fail("Only the recipient at the arrival terminal may collect an arrived parcel; returned parcels belong to their sender.");
        int slot=actor.getInventory().getFreeSlot();if(slot<0)return CityLifeService.fail("Keep one inventory slot empty for the whole original stack.");
        ItemStack stack;
        try{CompoundTag tag=TagParser.parseTag(parcel.item);stack=ItemStack.parseOptional(actor.registryAccess(),tag);}catch(Exception invalid){return CityLifeService.fail("The original item registry is unavailable. Exact escrow data remains preserved.");}
        if(stack.isEmpty())return CityLifeService.fail("The original item registry is unavailable. Exact escrow data remains preserved.");
        actor.getInventory().setItem(slot,stack);parcel.item="";parcel.status=ParcelStatus.CLAIMED;parcel.completedCycle=CityLifeService.cycle(actor.server);
        state.changed();SocietyServices.changed(actor.server);TransportService.retireFreight(actor.server,parcel.trip,parcel.id.toString());
        return CityLifeService.ok("Original parcel contents collected exactly once.",id.toString());
    }
    public static Outcome cancel(ServerPlayer actor,UUID id){
        var state=CityLifeService.state(actor.server);var parcel=state==null?null:state.parcel(id);
        if(parcel==null||!parcel.sender.equals(actor.getUUID())||parcel.status!=ParcelStatus.IN_TRANSIT)return CityLifeService.fail("Only the sender can cancel an undispatched parcel.");
        var trip=TransportService.trip(actor.server,parcel.trip);
        if(trip==null||trip.status()!=TransportState.Status.WAITING&&trip.status()!=TransportState.Status.BOARDING||trip.elapsed()>0||trip.leg()>0)
            return CityLifeService.fail("This cargo has already departed and must reach its next safe terminal.");
        var result=TransportService.cancelTrip(actor.server,actor.getUUID(),parcel.trip);if(!result.ok())return CityLifeService.fail(result.message());
        update(actor.server,state,parcel,CityLifeService.cycle(actor.server));return CityLifeService.ok("Dispatch cancelled; collect the original stack at its departure terminal.",id.toString());
    }
    private static boolean near(ServerPlayer actor,String id){
        var facility=InfrastructureServer.facility(actor.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(actor.serverLevel(),id)&&actor.distanceToSqr(Vec3.atCenterOf(facility.entrance()))<=24*24;
    }
}
