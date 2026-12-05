package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RegionalVehicleSelector;
import com.huntersandgates.transport.vehicle.MtsVehicleItems;
import com.huntersandgates.transport.vehicle.RoadModelBinding;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Server-side ownership actions use the same city property access and native gold account. */
public final class VehicleOwnershipService {
    private VehicleOwnershipService(){}
    /** Native organization ownership remains authoritative; operator privileges do not confer fleet ownership. */
    public static boolean mayManage(ServerPlayer player,Vehicle vehicle){
        if(vehicle==null)return false;
        long day=Math.max(0,SocietyServices.nativeData(player.server).getSimulationCycle());
        return controlsOwner(player,vehicle.owner())||player.getUUID().equals(vehicle.renter())&&day<=vehicle.rentalUntil();
    }
    public static boolean mayUse(ServerPlayer player,Vehicle vehicle){
        if(vehicle==null)return false;
        if(vehicle.canUse(player.getUUID(),Math.max(0,SocietyServices.nativeData(player.server).getSimulationCycle())))return true;
        if(vehicle.owner().kind()!=ActorKind.GUILD)return false;
        var guild=net.solocraft.guild.GuildSavedData.get(player.serverLevel()).getGuild(vehicle.owner().id());
        return guild!=null&&guild.canOperate(player.getUUID());
    }
    private static boolean controlsOwner(ServerPlayer player,Actor owner){
        if(owner.kind()==ActorKind.PLAYER)return player.getUUID().equals(owner.id());
        if(owner.kind()!=ActorKind.GUILD)return false;
        var guild=net.solocraft.guild.GuildSavedData.get(player.serverLevel()).getGuild(owner.id());
        return guild!=null&&player.getUUID().equals(guild.ownerUUID);
    }
    public static List<UUID> managedGuilds(ServerPlayer player){
        return net.solocraft.guild.GuildSavedData.get(player.serverLevel()).allGuilds().stream()
                .filter(g->player.getUUID().equals(g.ownerUUID)).map(g->g.id).sorted().toList();
    }
    public record UsedOffer(UUID registration,String model,int condition,long odometer,long price,String garage){}
    private static final String USED="huntersgates_used_listing";

    /** Used stock is an actual acquired registration, including its installed native parts. */
    public static List<UsedOffer> used(ServerPlayer player,String dealership){
        var dealer=dealer(player,dealership);var state=TransportService.state(player.server);
        if(dealer==null||state==null)return List.of();
        return state.vehicles().stream().filter(v->listedAt(player.server,v,dealer)).sorted(Comparator.comparing(Vehicle::id)).limit(64)
                .map(v->new UsedOffer(v.id(),v.model(),v.condition(),v.odometer(),usedPrice(v,85),v.garage())).toList();
    }
    public static long buybackQuote(ServerPlayer player,String dealership,UUID id){
        var dealer=dealer(player,dealership);var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(dealer==null||v==null||!controlsOwner(player,v.owner())||!saleReady(player.server,v,dealer)||v.nativeData().isEmpty())return -1;
        return usedPrice(v,60);
    }
    public static TransportService.TripResult sellUsed(ServerPlayer player,String dealership,UUID id,long expectedPrice){
        var dealer=dealer(player,dealership);var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        long price=buybackQuote(player,dealership,id);
        if(price<1||price!=expectedPrice)return fail("The vehicle or buyback quote changed. Store an owned, empty vehicle at this city's public parking first.");
        CompoundTag saved;
        try{saved=TagParser.parseTag(v.nativeData());var listing=new CompoundTag();listing.putInt("version",1);listing.putString("dealer",dealer.id());
            var extension=saved.getCompound("NeoForgeData");extension.put(USED,listing);saved.put("NeoForgeData",extension);
            if(saved.toString().length()>131_072)return fail("The vehicle data is full; its original parts and contents are preserved.");
        }catch(Exception invalid){return fail("The native vehicle record is unreadable; its original contents are preserved.");}
        Actor buyer=publicOwner(dealer.countryId());
        if(!transferMoney(player.server,buyer,v.owner(),price))return fail("The dealership needs "+price+" available public gold, and the owner's account must accept the payment.");
        if(!state.transferVehicle(id,v.owner(),buyer,v.garage()))throw new IllegalStateException("Preflighted used-vehicle seller changed on server thread");
        state.captureVehicle(id,saved.toString(),v.odometer(),v.condition(),VehicleStatus.STORED);SocietyServices.changed(player.server);
        return ok("Sold for "+price+" gold. The same vehicle, wear and installed parts are now in this dealership's used stock.",id);
    }
    public static TransportService.TripResult buyUsed(ServerPlayer player,String dealership,UUID id,long expectedPrice){
        return buyUsedFor(player,dealership,id,expectedPrice,new Actor(ActorKind.PLAYER,player.getUUID()));
    }
    public static TransportService.TripResult buyUsedGuild(ServerPlayer player,String dealership,UUID id,long expectedPrice,UUID guild){
        return buyUsedFor(player,dealership,id,expectedPrice,new Actor(ActorKind.GUILD,guild));
    }
    private static TransportService.TripResult buyUsedFor(ServerPlayer player,String dealership,UUID id,long expectedPrice,Actor buyer){
        var dealer=dealer(player,dealership);var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(dealer==null||v==null||!controlsOwner(player,buyer)||!listedAt(player.server,v,dealer)||!CityLifeService.canUseGarage(player,v.garage()))
            return fail("Choose an available used vehicle at this dealership using your own account or a guild you own.");
        long price=usedPrice(v,85);if(price!=expectedPrice)return fail("The used-vehicle quote changed; review its current price.");
        CompoundTag saved;
        try{saved=TagParser.parseTag(v.nativeData());saved.getCompound("NeoForgeData").remove(USED);}
        catch(Exception invalid){return fail("The stored vehicle is quarantined; its original components are preserved.");}
        if(!transferMoney(player.server,buyer,v.owner(),price))return fail("This used vehicle costs "+price+" gold from the selected owner account.");
        if(!state.transferVehicle(id,v.owner(),buyer,v.garage()))throw new IllegalStateException("Preflighted used-vehicle buyer changed on server thread");
        state.captureVehicle(id,saved.toString(),v.odometer(),v.condition(),VehicleStatus.STORED);SocietyServices.changed(player.server);
        return ok("Purchased the existing used vehicle for "+price+" gold. Collect it at its listed public parking address.",id);
    }
    public static TransportService.TripResult buyGuild(ServerPlayer player,String dealership,String garage,String model,UUID guild){
        Actor owner=new Actor(ActorKind.GUILD,guild);
        if(dealer(player,dealership)==null||!controlsOwner(player,owner)||!CityLifeService.canUseGarage(player,garage))
            return fail("Only the native guild owner may buy its fleet at a completed dealership and authorized garage.");
        return purchaseFor(player.server,owner,dealership,garage,model);
    }
    /** Trusted city demand adapter. Native actors and their finite wallets remain the only owners. */
    public static TransportService.TripResult purchaseFor(MinecraftServer server,Actor owner,String dealership,String garage,String model){
        var state=TransportService.state(server);var level=server.overworld();var dealer=InfrastructureServer.facility(level,dealership).orElse(null);
        var storage=InfrastructureServer.facility(level,garage).orElse(null);var offer=offer(model);
        if(state==null||offer==null||dealer==null||dealer.kind()!=FacilityKind.DEALERSHIP||storage==null||!dealer.site().equals(storage.site())
                ||storage.kind()!=FacilityKind.GARAGE&&storage.kind()!=FacilityKind.PARKING
                ||!InfrastructureServer.isReady(level,dealership)||!InfrastructureServer.isReady(level,garage)||!validBuyer(server,owner))
            return fail("The native owner, dealership and collection site must be available in the same city.");
        if((owner.kind()==ActorKind.CIVILIAN||owner.kind()==ActorKind.HUNTER)&&!publicParking(server,storage))return fail("NPC purchases require completed public parking.");
        // A new native choice buys an actual original already acquired by
        // this dealership. No model offer creates native parts or fuel.
        if(owner.kind()==ActorKind.CIVILIAN||owner.kind()==ActorKind.HUNTER){
            var role="huntersgates:city_bus".equals(model)?RegionalVehicleSelector.Role.BUS:RegionalVehicleSelector.Role.PRIVATE_CAR;
            var available=state.vehicles().stream().filter(v->listedAt(server,v,dealer)
                    &&RegionalRoadVehicles.nativeModel(v)&&!RegionalRoadVehicles.reserved(state,v))
                    .sorted(Comparator.comparing(Vehicle::id)).limit(64).toList();
            var original=RegionalRoadVehicles.select(server,dealer.countryId(),owner.id(),role,1,0,0,available);
            if(original!=null){
                long price=usedPrice(original,85);
                long owned=state.vehicles().stream().filter(v->v.owner().equals(owner)).count();
                if((owner.kind()==ActorKind.CIVILIAN||owner.kind()==ActorKind.HUNTER)&&owned>=1||owner.kind()==ActorKind.GUILD&&owned>=16)
                    return fail("This owner already has its bounded fleet allocation.");
                if(price<1||TransportService.balance(server,owner)<price)return fail("The selected native original is outside the owner's available funds.");
                CompoundTag saved;
                try{saved=TagParser.parseTag(original.nativeData());saved.getCompound("NeoForgeData").remove(USED);}
                catch(Exception invalid){return fail("The original vehicle is quarantined; no payment taken.");}
                if(!transferMoney(server,owner,original.owner(),price))return fail("The native original could not be funded.");
                if(!state.transferVehicle(original.id(),original.owner(),owner,original.garage()))
                    throw new IllegalStateException("Preflighted original vehicle stock changed on server thread");
                state.captureVehicle(original.id(),saved.toString(),original.odometer(),original.condition(),VehicleStatus.STORED);
                SocietyServices.changed(server);
                return ok("Purchased this dealership's original native vehicle using the owner's existing funds.",original.id());
            }
        }
        if(!RoadModelBinding.automobility(model))return fail("Native vehicles require one real original item or an available stored registration.");
        if(!ModList.get().isLoaded("automobility")||state.vehicles().size()>=TransportState.MAX_VEHICLES)return fail("Native vehicle registration capacity is unavailable.");
        long owned=state.vehicles().stream().filter(v->v.owner().equals(owner)).count();
        if((owner.kind()==ActorKind.CIVILIAN||owner.kind()==ActorKind.HUNTER)&&owned>=1||owner.kind()==ActorKind.GUILD&&owned>=16)
            return fail("This owner already has its bounded fleet allocation.");
        if(state.revenue(dealer.countryId())>TransportState.MAX_MONEY-offer.price()||!TransportService.spend(server,owner,offer.price()))
            return fail("The selected native account needs "+offer.price()+" gold.");
        UUID id=UUID.randomUUID();state.registerVehicle(new Vehicle(id,owner,model,garage,VehicleStatus.STORED,
                UUID.nameUUIDFromBytes(("vehicle:"+id).getBytes(StandardCharsets.UTF_8)),null,null,-1,offer.price(),true,Set.of(),0,100,""));
        state.revenue.merge(dealer.countryId(),offer.price(),Math::addExact);state.changed();SocietyServices.changed(server);
        return ok("Vehicle purchased with the registered owner's native funds. Its original registration is ready for collection.",id);
    }
    public static boolean ownedByActor(MinecraftServer server,Actor actor,Vehicle vehicle){
        if(vehicle==null||actor.kind()!=ActorKind.CIVILIAN&&actor.kind()!=ActorKind.HUNTER)return false;
        if(vehicle.owner().equals(actor))return true;
        if(actor.kind()!=ActorKind.HUNTER||vehicle.owner().kind()!=ActorKind.GUILD)return false;
        var hunter=SocietyServices.nativeData(server).getHunterProfile(actor.id());
        var guild=net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(vehicle.owner().id());
        return hunter!=null&&hunter.status==com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE&&guild!=null
                &&guild.id.equals(hunter.slrGuildId)&&guild.hunters.stream().anyMatch(member->actor.id().equals(member.id));
    }
    private static boolean validBuyer(MinecraftServer server,Actor actor){
        if(actor.kind()==ActorKind.GUILD)return net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(actor.id())!=null;
        if(actor.kind()==ActorKind.CIVILIAN){var city=CityLifeService.state(server);var person=city==null?null:city.civilian(actor.id());return person!=null&&person.health()>0;}
        if(actor.kind()==ActorKind.HUNTER){var hunter=SocietyServices.nativeData(server).getHunterProfile(actor.id());return hunter!=null&&hunter.status==com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;}
        return actor.kind()==ActorKind.PLAYER&&server.getPlayerList().getPlayer(actor.id())!=null;
    }
    private static InfrastructurePlan.Facility dealer(ServerPlayer player,String id){
        if(player.serverLevel()!=player.server.overworld())return null;
        var site=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return site!=null&&site.kind()==FacilityKind.DEALERSHIP&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&player.distanceToSqr(Vec3.atCenterOf(site.entrance()))<=24*24?site:null;
    }
    private static boolean publicParking(MinecraftServer server,InfrastructurePlan.Facility storage){
        var city=CityLifeService.state(server);var property=city==null||storage==null?null:city.property(storage.id());
        return storage!=null&&storage.kind()==FacilityKind.PARKING&&property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                &&property.renter()==null&&InfrastructureServer.isReady(server.overworld(),storage.id());
    }
    private static boolean saleReady(MinecraftServer server,Vehicle v,InfrastructurePlan.Facility dealer){
        if(v.status()!=VehicleStatus.STORED||v.trip()!=null||v.renter()!=null||v.condition()<1||offer(v.model())==null)return false;
        if(RegionalRoadVehicles.nativeModel(v)&&RegionalRoadVehicles.reserved(TransportService.state(server),v))return false;
        var parking=InfrastructureServer.facility(server.overworld(),v.garage()).orElse(null);
        if(parking==null||!parking.site().equals(dealer.site())||!publicParking(server,parking))return false;
        try{return !v.nativeData().isEmpty()&&!hasCargo(TagParser.parseTag(v.nativeData()));}catch(Exception invalid){return false;}
    }
    private static boolean listedAt(MinecraftServer server,Vehicle v,InfrastructurePlan.Facility dealer){
        if(!v.owner().equals(publicOwner(dealer.countryId()))||!saleReady(server,v,dealer))return false;
        try{var listing=TagParser.parseTag(v.nativeData()).getCompound("NeoForgeData").getCompound(USED);
            return listing.getInt("version")==1&&listing.getString("dealer").equals(dealer.id());}catch(Exception invalid){return false;}
    }
    private static TransportService.Offer offer(String model){return RoadVehicleCatalog.display(model);}
    private static long usedPrice(Vehicle v,int percent){var offer=offer(v.model());return offer==null?-1:Math.max(1,offer.price()*Math.max(20,v.condition())*percent/10_000);}
    private static Actor publicOwner(int country){return new Actor(ActorKind.PUBLIC,new UUID(0,country+1));}
    static boolean transferMoney(MinecraftServer server,Actor payer,Actor payee,long amount){
        if(amount<1||TransportService.balance(server,payer)<amount||TransportService.balance(server,payee)>TransportState.MAX_MONEY-amount)return false;
        if(payee.kind()==ActorKind.PLAYER&&server.getPlayerList().getPlayer(payee.id())==null)return false;
        if(payee.kind()==ActorKind.GUILD){var data=SocietyServices.nativeData(server);
            if(net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(payee.id())==null
                    ||!com.nexshey.huntersociety.economy.GuildTreasuryManager.isPlayerOwned(payee.id(),data)&&data.getProfile(payee.id())==null)return false;}
        var city=CityLifeService.state(server);
        if((payer.kind()==ActorKind.PUBLIC||payer.kind()==ActorKind.CIVILIAN)&&(city==null||city.externalOutflow()>CityLifeState.MAX_MONEY-amount))return false;
        if((payee.kind()==ActorKind.PUBLIC||payee.kind()==ActorKind.CIVILIAN)&&(city==null||city.externalInflow()>CityLifeState.MAX_MONEY-amount))return false;
        if(!TransportService.spend(server,payer,amount))return false;
        // Native wallet operations above have no callbacks or asynchronous work between this preflight and commit.
        if(!TransportService.credit(server,payee,amount))throw new IllegalStateException("Preflighted native vehicle payment recipient changed on server thread");
        return true;
    }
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
        if(tag instanceof CompoundTag nativeSaved&&"mts".equals(nativeSaved.getCompound("NeoForgeData").getString(RoadVehicleBackends.PROVIDER_TAG)))
            return !RoadVehicleBackends.mtsAvailable()||MtsVehicleItems.snapshotCargo(nativeSaved);
        if(tag instanceof CompoundTag c){for(String key:c.getAllKeys()){Tag value=c.get(key);if(key.equalsIgnoreCase("items")&&value instanceof ListTag list&&!list.isEmpty())return true;if(hasCargo(value))return true;}}
        else if(tag instanceof ListTag list){for(Tag item:list)if(hasCargo(item))return true;}return false;
    }
    public static TransportService.TripResult keys(ServerPlayer player,UUID id,boolean locked,UUID guest,boolean grant){
        var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(v==null||!controlsOwner(player,v.owner()))return fail("Only the registered owner or native guild owner may change vehicle keys.");
        Set<UUID> keys=new HashSet<>(v.keys());if(guest!=null){if(grant)keys.add(guest);else keys.remove(guest);}
        if(!state.setKeys(id,v.owner(),locked,keys))return fail("The key limit is sixteen named drivers.");
        SocietyServices.changed(player.server);return ok(locked?"Vehicle locked; the owner and named key holders retain access.":"Vehicle unlocked for public use.",id);
    }
    public static TransportService.TripResult repair(ServerPlayer player,UUID id){
        var state=TransportService.state(player.server);var v=state==null?null:state.vehicle(id);
        if(RegionalRoadVehicles.nativeModel(v))return fail("Native vehicles require their actual replacement parts and repair process. Their original parts and cargo are preserved.");
        if(v==null||!controlsOwner(player,v.owner())||v.trip()!=null||v.renter()!=null
                ||v.status()!=VehicleStatus.STORED&&v.status()!=VehicleStatus.WRECKED)return fail("Store an owned vehicle before requesting repairs.");
        var facility=InfrastructureServer.facility(player.serverLevel(),v.garage()).orElse(null);
        if(facility==null||!CityLifeService.canUseGarage(player,v.garage())||player.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24)return fail("Request repairs at the vehicle's authorized garage.");
        if(v.condition()==100)return ok("The registered vehicle is already in full condition.",id);
        long fee=Math.max(1,v.purchasePrice()*(100-v.condition())/500);
        if(state.revenue(facility.countryId())>TransportState.MAX_MONEY-fee||!TransportService.spend(player.server,v.owner(),fee))return fail("Repair costs "+fee+" gold from the registered owner account.");
        state.captureVehicle(id,v.status()==VehicleStatus.WRECKED?"":v.nativeData(),v.odometer(),100,VehicleStatus.STORED);
        state.revenue.merge(facility.countryId(),fee,Math::addExact);state.changed();SocietyServices.changed(player.server);
        return ok("Vehicle repaired for "+fee+" gold. Destroyed parts and previously dropped cargo are not recreated.",id);
    }
    private static TransportService.TripResult fail(String message){return new TransportService.TripResult(false,message,null);}
    private static TransportService.TripResult ok(String message,UUID id){return new TransportService.TripResult(true,message,id);}
}
