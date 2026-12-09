package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.RegionalFreightService;
import com.huntersandgates.country.CountryServer;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import java.util.Comparator;
import net.solocraft.entity.HunterEntity;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.immersion.MiningWorkPolicy;
import com.huntersandgates.immersion.NativeMiningWork;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.LivingEntity;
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

    /** The original commerce lot remains the only serialized item owner.
     * This parcel joins the existing vehicle/recovery lifecycle by reference,
     * with the same native Society primary owning both sides of the link. */
    public static boolean dispatchCommerceLot(MinecraftServer server,CommerceState commerce,CommerceState.Lot lot,
                                               String origin,String destination,long maximumFare){
        if(server==null||!server.isSameThread()||maximumFare<0||commerce==null||lot==null)return false;
        var services=SocietyServices.state(server);var city=services==null?null:services.cityLife();
        if(services==null||services.commerce()!=commerce||commerce.lot(lot.id)!=lot||city.parcels.size()>=512
                ||lot.status!=CommerceState.LotStatus.IN_TRANSIT||lot.owner.kind()!=CommerceState.Kind.HUNTER
                ||lot.roadFreight==null||lot.roadFreight.parcel()!=null||lot.freight!=null||lot.stack.isEmpty())return false;
        var from=InfrastructureServer.facility(server.overworld(),origin).orElse(null);
        var to=InfrastructureServer.facility(server.overworld(),destination).orElse(null);
        if(from==null||to==null||to.kind()!=FacilityKind.AUCTION_HOUSE||city.property(origin)==null||city.property(destination)==null
                ||!lot.roadFreight.origin().isEmpty()&&!lot.roadFreight.origin().equals(origin)
                ||lot.roadFreight.origin().isEmpty()&&from.kind()!=FacilityKind.AUCTION_HOUSE
                ||!RegionalFreightService.roadLegAllowed(server,lot,from.countryId(),to.countryId())
                ||!InfrastructureServer.isReady(server.overworld(),origin)||!InfrastructureServer.isReady(server.overworld(),destination)
                ||ItemStack.parseOptional(server.overworld().registryAccess(),lot.stack).isEmpty())return false;
        var profile=SocietyServices.nativeData(server).getHunterProfile(lot.owner.id());
        if(profile==null||profile.status!=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE)return false;
        var previous=lot.roadFreight;UUID id=UUID.randomUUID();
        var parcel=new Parcel(id,lot.owner.id(),lot.owner.id(),origin,destination,"",CityLifeService.cycle(server),lot.id);
        lot.roadFreight=new CommerceState.RoadFreight(id,server.overworld().getGameTime(),origin);city.parcels.put(id,parcel);
        var booked=TransportService.requestCommerceFreight(server,lot.owner.id(),origin,destination,id,maximumFare);
        if(!booked.ok()){city.parcels.remove(id);lot.roadFreight=previous;return false;}
        parcel.trip=booked.tripId();commerce.changedRegionalFreight(lot);city.changed();SocietyServices.changed(server);return true;
    }

    /** Internal booking preflight; a client label cannot nominate cargo. */
    public static boolean commerceDispatchCandidate(MinecraftServer server,UUID buyer,String origin,String destination,UUID id){
        if(server==null||!server.isSameThread()||buyer==null||id==null)return false;
        var city=CityLifeService.state(server);var parcel=city==null?null:city.parcel(id);
        var lot=commerceLot(server,parcel);
        return lot!=null&&parcel.trip==null&&parcel.status==ParcelStatus.IN_TRANSIT&&parcel.sender.equals(buyer)
                &&parcel.origin.equals(origin)&&parcel.destination.equals(destination);
    }
    private static CommerceState.Lot commerceLot(MinecraftServer server,Parcel parcel){
        if(parcel==null||!parcel.commerceOwned()||parcel.guildOwned()||!parcel.item.isEmpty()
                ||!parcel.sender.equals(parcel.recipient))return null;
        var services=SocietyServices.state(server);var lot=services==null?null:services.commerce().lot(parcel.commerceLot);
        return lot!=null&&lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.owner.kind()==CommerceState.Kind.HUNTER
                &&lot.owner.id().equals(parcel.sender)&&lot.freight==null&&!lot.stack.isEmpty()&&lot.roadFreight!=null
                &&parcel.id.equals(lot.roadFreight.parcel())&&parcel.origin.equals(lot.roadFreight.origin())?lot:null;
    }
    private static TransportState.ActorKind parcelActor(Parcel parcel){
        return parcel.municipalOwned()?TransportState.ActorKind.PUBLIC:parcel.commerceOwned()?TransportState.ActorKind.HUNTER:parcel.guildOwned()?TransportState.ActorKind.GUILD:TransportState.ActorKind.PLAYER;
    }

    /** Releases the exact regional lot only after the original native ticket
     * or matching incident tow reaches its recorded terminal. No item copy is
     * moved into the parcel, a vehicle inventory, or an invented account. */
    public static boolean completeCommerceShipment(MinecraftServer server,CommerceState commerce,CommerceState.Lot lot,long cycle){
        if(server==null||!server.isSameThread()||lot==null||lot.roadFreight==null||lot.roadFreight.parcel()==null||cycle<0)return false;
        var services=SocietyServices.state(server);var city=services==null?null:services.cityLife();
        if(services==null||services.commerce()!=commerce||commerce.lot(lot.id)!=lot)return false;
        var parcel=city.parcel(lot.roadFreight.parcel());if(commerceLot(server,parcel)!=lot||cycle<parcel.openedCycle)return false;
        update(server,city,parcel,cycle);
        if(parcel.status!=ParcelStatus.READY&&parcel.status!=ParcelStatus.RETURNED)return false;
        var trip=TransportService.trip(server,parcel.trip);
        if(trip==null||!trip.terminal()||trip.materialized()||trip.actor().kind()!=TransportState.ActorKind.HUNTER
                ||!trip.actor().id().equals(lot.owner.id())||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||!trip.cargo().equals(parcel.id.toString())||!trip.origin().equals(parcel.origin)||!trip.destination().equals(parcel.destination))return false;
        var terminal=InfrastructureServer.facility(server.overworld(),parcel.collectionFacility()).orElse(null);
        var countries=CountryServer.data(server);var citizen=countries.healthy()?countries.state().citizen(lot.owner.id()):null;
        if(terminal==null||citizen==null||!InfrastructureServer.isReady(server.overworld(),terminal.id())
                ||ItemStack.parseOptional(server.overworld().registryAccess(),lot.stack).isEmpty())return false;
        var transport=TransportService.state(server);
        if(transport.refund(trip.actor())>0&&!TransportService.claimRefund(server,trip.actor()))return false;
        lot.stockCountry=terminal.countryId();lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
        boolean delivered=lot.stockCountry==citizen.residence();
        lot.status=delivered?CommerceState.LotStatus.STORED:CommerceState.LotStatus.IN_TRANSIT;
        lot.roadFreight=delivered?null:new CommerceState.RoadFreight(null,server.overworld().getGameTime(),terminal.id());
        parcel.status=ParcelStatus.CLAIMED;parcel.completedCycle=cycle;commerce.changedRegionalFreight(lot);city.changed();
        TransportService.retireFreight(server,trip.id(),parcel.id.toString());SocietyServices.changed(server);return true;
    }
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
    /** Returns -1 when the world has no eligible local freight infrastructure, zero for
     * deferred work, or the count committed to the exact parcel. Only -1 permits the
     * existing direct native collection path; a blocked or outstanding shipment never bypasses it. */
    public static int tryDispatchNearby(MinecraftServer server,GuildData guild,GateMiningOperation op,
                                        HunterEntity porter,int country){
        if(server==null||!server.isSameThread()||!NativeMiningWork.eligiblePorter(server,guild,porter,country))return 0;
        var data=SocietyServices.nativeData(server);
        if(!NativeMiningWork.validStoredOperation(server,data,guild,op)||op.stored<=0)return 0;
        var state=CityLifeService.state(server);
        if(state==null)return 0;
        if(state.parcels.values().stream().anyMatch(p->p.guildOwned()&&p.sender.equals(guild.id)
                &&p.status!=ParcelStatus.CLAIMED))return 0;
        var level=server.overworld();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null)return -1;
        var gate=level.getEntity(op.gateId);
        if(gate==null||porter.distanceToSqr(gate)>16*16||!porter.hasLineOfSight(gate))return 0;
        var candidates=plan.facilities().stream().filter(f->f.countryId()==country)
                .filter(f->{var property=state.property(f.id());return property!=null
                        &&property.owner().kind()==OwnerKind.PUBLIC&&!property.locked();}).toList();
        var origins=candidates.stream().filter(f->gate.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=24*24
                &&porter.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=24*24)
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->gate.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        var depots=candidates.stream().filter(f->state.property(f.id()).kind().equals("RESOURCE_DEPOT"))
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->gate.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        if(origins.isEmpty()||depots.isEmpty())return -1;
        if(origins.stream().noneMatch(a->depots.stream().anyMatch(b->!a.id().equals(b.id()))))return -1;
        long budget=MiningWorkPolicy.freightBudget(GuildTreasuryManager.balance(guild,data));
        if(budget==0)return 0;
        for(var origin:origins)for(var depot:depots){
            if(origin.id().equals(depot.id()))continue;
            int sent=dispatchGuildCrystals(server,guild,op,porter,origin.id(),depot.id(),budget);
            if(sent>0)return sent;
        }
        return 0;
    }

    /** A loaded porter at a commissioned origin hands actual mined crystals to the existing freight owner.
     * Source debit occurs once, only after the native guild account books the route. */
    public static int dispatchGuildCrystals(MinecraftServer server,GuildData guild,GateMiningOperation op,
                                           LivingEntity porter,String origin,String destination,long maximumFare){
        if(server==null||!server.isSameThread()||porter==null||!porter.isAlive()||porter.isRemoved()
                ||porter.level()!=server.overworld()||maximumFare<0)return 0;
        var data=SocietyServices.nativeData(server);
        var countries=CountryServer.data(server);
        if(!countries.healthy()||!(porter instanceof HunterEntity hunter))return 0;
        int country=countries.state().countryAt(porter.getX(),porter.getZ());
        if(!NativeMiningWork.eligiblePorter(server,guild,hunter,country)
                ||!NativeMiningWork.validStoredOperation(server,data,guild,op))return 0;
        maximumFare=Math.min(maximumFare,MiningWorkPolicy.freightBudget(GuildTreasuryManager.balance(guild,data)));
        if(maximumFare<=0)return 0;
        var state=CityLifeService.state(server);
        if(state==null||state.parcels.size()>=512||state.parcels.values().stream()
                .anyMatch(p->p.guildOwned()&&p.sender.equals(guild.id)&&p.status!=ParcelStatus.CLAIMED))return 0;
        var from=state.property(origin);var to=state.property(destination);
        if(from==null||to==null||origin.equals(destination)||!to.kind.equals("RESOURCE_DEPOT")
                ||from.country!=country||to.country!=country||from.owner.kind()!=OwnerKind.PUBLIC||from.locked
                ||to.owner.kind()!=OwnerKind.PUBLIC||to.locked
                ||!InfrastructureServer.isReady(server.overworld(),origin)
                ||!InfrastructureServer.isReady(server.overworld(),destination))return 0;
        var facility=InfrastructureServer.facility(server.overworld(),origin).orElse(null);
        var gate=server.overworld().getEntity(op.gateId);
        if(facility==null||gate==null||gate.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24
                ||porter.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24
                ||porter.distanceToSqr(gate)>16*16||!porter.hasLineOfSight(gate))return 0;
        var crystal=GuildStorageManager.crystalForRank(op.gateRank);
        if(crystal==null||crystal==Items.AIR)return 0;
        var stack=new ItemStack(crystal);
        if(GuildStorageManager.crystalRank(stack)!=op.gateRank)return 0;
        int offered=MiningWorkPolicy.offer(op.stored,stack.getMaxStackSize());if(offered==0)return 0;
        stack.setCount(offered);
        String exact=stack.save(server.overworld().registryAccess()).toString();
        int bytes=exact.getBytes(StandardCharsets.UTF_8).length;
        if(bytes>65_536||state.parcels.values().stream().mapToLong(p->p.item.getBytes(StandardCharsets.UTF_8).length).sum()+bytes>8*1024*1024)return 0;
        var quote=TransportService.quote(server,origin,destination,maximumFare,java.util.EnumSet.of(TransportState.Mode.FREIGHT_ROAD));
        if(!quote.available()||quote.legs().stream().anyMatch(route->route.status()!=TransportState.ServiceStatus.READY))return 0;
        UUID id=UUID.randomUUID();var parcel=new Parcel(id,guild.id,guild.id,origin,destination,exact,CityLifeService.cycle(server));
        parcel.guildCrystalRank=op.gateRank;
        var booked=TransportService.requestGuildFreight(server,guild.id,origin,destination,id,maximumFare);
        if(!booked.ok())return 0;
        parcel.trip=booked.tripId();state.parcels.put(id,parcel);
        op.stored-=offered;
        NativeMiningWork.recordPorterDispatch(server,hunter);
        state.changed();data.setDirty();return offered;
    }

    public static void advance(MinecraftServer server,CityLifeState state,long cycle,int budget){
        List<Parcel> parcels=new ArrayList<>(state.parcels.values());
        for(int work=0;work<Math.min(Math.clamp(budget,0,16),parcels.size());work++){
            if(state.parcelCursor>=parcels.size())state.parcelCursor=0;
            var parcel=parcels.get(state.parcelCursor++);update(server,state,parcel,cycle);
            if(parcel.guildOwned())unloadGuildCrystals(server,state,parcel,cycle);
            if(parcel.municipalOwned())MunicipalRegionalSupply.complete(server,state,parcel,cycle);
        }
        boolean removed=state.parcels.entrySet().removeIf(e->e.getValue().status==ParcelStatus.CLAIMED&&cycle-e.getValue().completedCycle>30);if(removed)state.changed();
    }
    /** A visible native carrier refers to this existing exact-item escrow;
     * creating the vehicle never copies the item into another inventory. */
    public static boolean carriesParcel(MinecraftServer server,TransportState.Trip trip){
        if(trip==null||trip.terminal()||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||(trip.actor().kind()!=TransportState.ActorKind.PLAYER&&trip.actor().kind()!=TransportState.ActorKind.GUILD
                    &&trip.actor().kind()!=TransportState.ActorKind.HUNTER&&trip.actor().kind()!=TransportState.ActorKind.PUBLIC))return false;
        var state=CityLifeService.state(server);if(state==null)return false;
        try{
            var parcel=state.parcel(UUID.fromString(trip.cargo()));
            return parcel!=null&&parcel.status==ParcelStatus.IN_TRANSIT&&parcel.recovery==null
                    &&(parcel.municipalOwned()?MunicipalRegionalSupply.carries(server,state,parcel)
                        &&trip.origin().equals(parcel.transportOrigin())&&trip.destination().equals(parcel.destination):parcel.commerceOwned()?commerceLot(server,parcel)!=null:!parcel.item.isEmpty())
                    &&trip.id().equals(parcel.trip)&&trip.actor().id().equals(parcel.sender)
                    &&trip.actor().kind()==parcelActor(parcel);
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
        if(trip==null||!trip.cargo().equals(parcel.id.toString())||!trip.actor().id().equals(parcel.sender)||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||trip.actor().kind()!=parcelActor(parcel))return;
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
    /** Native inventory capacity decides how much of the original parcel is released.
     * A cancelled carrier returns through the existing recovery terminal, not an invented Gate balance. */
    private static void unloadGuildCrystals(MinecraftServer server,CityLifeState state,Parcel parcel,long cycle){
        if(parcel.status==ParcelStatus.CLAIMED){
            TransportService.retireFreight(server,parcel.trip,parcel.id.toString());return;
        }
        if(parcel.status!=ParcelStatus.READY&&parcel.status!=ParcelStatus.RETURNED)return;
        var trip=TransportService.trip(server,parcel.trip);
        if(trip==null||!trip.terminal()||trip.materialized()||trip.actor().kind()!=TransportState.ActorKind.GUILD
                ||!parcel.sender.equals(trip.actor().id())||!parcel.id.toString().equals(trip.cargo())
                ||trip.purpose()!=TransportState.Purpose.FREIGHT)return;
        if(!InfrastructureServer.isReady(server.overworld(),parcel.collectionFacility()))return;
        var data=SocietyServices.nativeData(server);var guild=GuildSavedData.get(server.overworld()).getGuild(parcel.sender);
        if(!NativeMiningWork.autonomousGuild(server,data,guild))return;
        ItemStack stack;
        try{stack=ItemStack.parseOptional(server.overworld().registryAccess(),TagParser.parseTag(parcel.item));}
        catch(Exception unavailable){return;}
        int rank=parcel.guildCrystalRank;
        var crystal=GuildStorageManager.crystalForRank(rank);
        if(crystal==null||crystal==Items.AIR||stack.isEmpty()||!stack.is(crystal)||GuildStorageManager.crystalRank(stack)!=rank)return;
        int offered=stack.getCount();
        if(offered<=0||offered>MiningWorkPolicy.MAX_BATCH||offered>stack.getMaxStackSize())return;
        int before=GuildStorageManager.countCrystals(server,guild,rank);
        if(before<0||before>Integer.MAX_VALUE-offered)return;
        GuildStorageManager.insert(server,guild,stack.copy());
        int after=GuildStorageManager.countCrystals(server,guild,rank);
        int delivered=MiningWorkPolicy.delivered(offered,before,after);
        if(delivered==0)return;
        stack.shrink(delivered);
        if(stack.isEmpty()){
            parcel.item="";parcel.status=ParcelStatus.CLAIMED;parcel.completedCycle=cycle;
            TransportService.retireFreight(server,parcel.trip,parcel.id.toString());
        }else parcel.item=stack.save(server.overworld().registryAccess()).toString();
        state.changed();data.setDirty();GuildSavedData.get(server.overworld()).markDirty();
    }

    public static Outcome claim(ServerPlayer actor,UUID id){
        var state=CityLifeService.state(actor.server);var parcel=state==null?null:state.parcel(id);
        if(parcel==null||parcel.guildOwned()||parcel.commerceOwned()||parcel.municipalOwned())return CityLifeService.fail("Parcel not found.");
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
        if(parcel==null||parcel.guildOwned()||parcel.commerceOwned()||parcel.municipalOwned()||!parcel.sender.equals(actor.getUUID())||parcel.status!=ParcelStatus.IN_TRANSIT)return CityLifeService.fail("Only the sender can cancel an undispatched parcel.");
        var trip=TransportService.trip(actor.server,parcel.trip);
        if(trip==null||trip.status()!=TransportState.Status.WAITING&&trip.status()!=TransportState.Status.BOARDING||trip.elapsed()>0||trip.leg()>0)
            return CityLifeService.fail("This cargo has already departed and must reach its next safe terminal.");
        var result=TransportService.cancelTrip(actor.server,actor.getUUID(),parcel.trip);if(!result.ok())return CityLifeService.fail(result.message());
        update(actor.server,state,parcel,CityLifeService.cycle(actor.server));return CityLifeService.ok("Dispatch cancelled; collect the original stack at its departure terminal.",id.toString());
    }
    private static boolean near(ServerPlayer actor,String id){
        var facility=InfrastructureServer.facility(actor.serverLevel(),id).orElse(null);
        return facility!=null&&(facility.nativeParking()?com.huntersandgates.city.infrastructure.NativeParkingAccess.atService(actor,facility)
                :InfrastructureServer.isReady(actor.serverLevel(),id)&&actor.distanceToSqr(Vec3.atCenterOf(facility.entrance()))<=24*24);
    }
}
