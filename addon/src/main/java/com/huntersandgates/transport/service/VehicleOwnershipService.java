package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Server-side ownership actions use the same city property access and native gold account. */
public final class VehicleOwnershipService {
    private VehicleOwnershipService(){}
    public static TransportService.TripResult rent(ServerPlayer player,String facility,String model,int days){
        var state=TransportService.state(player.server);var site=InfrastructureServer.facility(player.serverLevel(),facility).orElse(null);
        var offer=TransportService.OFFERS.stream().filter(o->o.model().equals(model)).findFirst().orElse(null);
        if(state==null||offer==null||site==null||days<1||days>7||!CityLifeService.canUseGarage(player,facility)
                ||player.distanceToSqr(Vec3.atCenterOf(site.entrance()))>24*24)return fail("Rent at a completed garage or public parking facility that you may use.");
        if(!ModList.get().isLoaded("automobility")||state.vehicles().size()>=TransportState.MAX_VEHICLES)return fail("The native vehicle engine or registration capacity is unavailable.");
        if(state.vehicles().stream().anyMatch(v->player.getUUID().equals(v.renter())))return fail("Return your current rental before renting another vehicle.");
        long fee=Math.max(20,offer.price()/20)*days;
        if(state.revenue(site.countryId())>TransportState.MAX_MONEY-fee||!PlayerGuildFunds.spend(player,fee))return fail("Rental costs "+fee+" gold.");
        long cycle=Math.max(0,SocietyServices.nativeData(player.server).getSimulationCycle());UUID id=UUID.randomUUID();
        state.registerVehicle(new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,site.countryId()+1)),model,facility,VehicleStatus.STORED,
                UUID.nameUUIDFromBytes(("vehicle:"+id).getBytes(StandardCharsets.UTF_8)),null,player.getUUID(),cycle+days,offer.price(),true,Set.of(),0,100,""));
        state.revenue.merge(site.countryId(),fee,Math::addExact);state.changed();SocietyServices.changed(player.server);
        return ok("Rental registered through society day "+(cycle+days)+". Collect it here; return it with its storage empty.",id);
    }
    public static TransportService.TripResult returnRental(ServerPlayer player,UUID id){
        var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(v==null||!player.getUUID().equals(v.renter())||v.status()!=VehicleStatus.STORED||v.trip()!=null)return fail("Store the rental at its original garage before returning it.");
        var facility=InfrastructureServer.facility(player.serverLevel(),v.garage()).orElse(null);
        if(facility==null||player.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24)return fail("Return the rental at its original garage.");
        try{if(!v.nativeData().isEmpty()&&hasCargo(TagParser.parseTag(v.nativeData())))return fail("Remove all cargo from the native vehicle storage before returning it.");}
        catch(Exception invalid){return fail("The stored native vehicle is quarantined; its contents are preserved.");}
        state.vehicles.remove(id);state.changed();SocietyServices.changed(player.server);return ok("Rental returned. The paid hire period is complete.",id);
    }
    private static boolean hasCargo(Tag tag){
        if(tag instanceof CompoundTag c){for(String key:c.getAllKeys()){Tag value=c.get(key);if(key.equalsIgnoreCase("items")&&value instanceof ListTag list&&!list.isEmpty())return true;if(hasCargo(value))return true;}}
        else if(tag instanceof ListTag list){for(Tag item:list)if(hasCargo(item))return true;}return false;
    }
    public static TransportService.TripResult keys(ServerPlayer player,UUID id,boolean locked,UUID guest,boolean grant){
        var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(v==null||!v.owner().equals(new Actor(ActorKind.PLAYER,player.getUUID())))return fail("Only the registered owner may change vehicle keys.");
        Set<UUID> keys=new HashSet<>(v.keys());if(guest!=null){if(grant)keys.add(guest);else keys.remove(guest);}
        if(!state.setKeys(id,v.owner(),locked,keys))return fail("The key limit is sixteen named drivers.");
        SocietyServices.changed(player.server);return ok(locked?"Vehicle locked; the owner and named key holders retain access.":"Vehicle unlocked for public use.",id);
    }
    public static TransportService.TripResult repair(ServerPlayer player,UUID id){
        var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(v==null||!v.owner().equals(new Actor(ActorKind.PLAYER,player.getUUID()))||v.trip()!=null||v.renter()!=null
                ||v.status()!=VehicleStatus.STORED&&v.status()!=VehicleStatus.WRECKED)return fail("Store an owned vehicle before requesting repairs.");
        var facility=InfrastructureServer.facility(player.serverLevel(),v.garage()).orElse(null);
        if(facility==null||!CityLifeService.canUseGarage(player,v.garage())||player.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24)return fail("Request repairs at the vehicle's authorized garage.");
        if(v.condition()==100)return ok("The registered vehicle is already in full condition.",id);
        long fee=Math.max(1,v.purchasePrice()*(100-v.condition())/500);
        if(state.revenue(facility.countryId())>TransportState.MAX_MONEY-fee||!PlayerGuildFunds.spend(player,fee))return fail("Repair costs "+fee+" gold.");
        state.captureVehicle(id,v.status()==VehicleStatus.WRECKED?"":v.nativeData(),v.odometer(),100,VehicleStatus.STORED);
        state.revenue.merge(facility.countryId(),fee,Math::addExact);state.changed();SocietyServices.changed(player.server);
        return ok("Vehicle repaired for "+fee+" gold. Destroyed parts and previously dropped cargo are not recreated.",id);
    }
    private static TransportService.TripResult fail(String message){return new TransportService.TripResult(false,message,null);}
    private static TransportService.TripResult ok(String message,UUID id){return new TransportService.TripResult(true,message,id);}
}
