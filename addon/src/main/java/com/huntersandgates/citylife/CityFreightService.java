package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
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
    public static Outcome send(ServerPlayer sender,String origin,String destination,UUID recipient,long maximumFare){
        return send(sender,origin,destination,recipient,maximumFare,false);
    }
    /** Explicit voluntary freight donation. Existing player fare, native
     * shipment and exact item escrow remain the only transport owners. */
    public static Outcome sendMunicipalSupply(ServerPlayer sender,String origin,String destination,long maximumFare){
        var level=sender.serverLevel();var state=CityLifeService.state(sender.server);
        if(!sender.server.isSameThread()||level!=sender.server.overworld()||!sender.isAlive()||sender.isRemoved()
                ||sender.isCreative()||sender.isSpectator()||TrainingService.active(sender)||state==null||state.reconstructionCommit)
            return CityLifeService.fail("Municipal freight is unavailable.");
        var from=state.property(origin);var to=state.property(destination);
        if(from==null||to==null||from.country()!=to.country()
                ||MunicipalSupplyIntake.donationPlan(level,state,destination,sender.getMainHandItem())==null)
            return CityLifeService.fail("Use a current same-country workshop demand, one ordinary stack of at most 16 needed materials and available public stock space.");
        return send(sender,origin,destination,sender.getUUID(),maximumFare,true);
    }
    private static Outcome send(ServerPlayer sender,String origin,String destination,UUID recipient,long maximumFare,boolean municipal){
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
        if(municipal)parcel.municipalDonation=true;
        var booked=TransportService.requestFreight(sender,origin,destination,id.toString(),maximumFare);
        if(!booked.ok())return CityLifeService.fail(booked.message());
        parcel.trip=booked.tripId();state.parcels.put(id,parcel);held.shrink(held.getCount());state.changed();SocietyServices.changed(sender.server);
        return CityLifeService.ok("Parcel "+id+" dispatched. "+(municipal
                ?"Voluntary municipal supply: unload only against live eligible demand, otherwise collect it normally."
                :"Its original item and components are held once until arrival."),id.toString());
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

    /** At most one new public shipment per pass, with at most one outstanding
     * shipment for each original workshop. Every source remains local to its
     * saved cohort, except the original primary workshop's regional donors. */
    private static void dispatchMunicipalSupply(MinecraftServer server,CityLifeState state,long cycle){
        if(!server.isSameThread()||state.reconstructionCommit||state.parcels.size()>=512)return;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return;
        for(var to:plan.repairSuppliers())if(dispatchMunicipalSupply(server,state,cycle,plan,to))return;
    }
    private static boolean dispatchMunicipalSupply(MinecraftServer server,CityLifeState state,long cycle,
                                                    InfrastructurePlan plan,InfrastructurePlan.Facility to){
        var level=server.overworld();
        if(!to.municipalWorkshopAssetRepair()||state.publicBalance(to.countryId())<=100
                ||MunicipalRepairSupply.storage(level,state,to)==null
                ||state.parcels.values().stream().anyMatch(p->p.destination.equals(to.id())&&p.status!=ParcelStatus.CLAIMED
                    &&(p.municipalPublicSupply()||p.municipalDonation())))return false;
        int inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            var type=MunicipalRepairProduction.workshopHardwareRequired(level,state,job,to);
            if(type!=Items.CRAFTING_TABLE&&type!=Items.FURNACE&&type!=Items.LECTERN)continue;
            if(MunicipalRepairProduction.workshopHardwareAvailable(level,state,job,to))continue;
            var item=new ItemStack(type);
            if(MunicipalSupplyIntake.donationPlan(level,state,to.id(),item)==null)continue;
            var origins=new ArrayList<>(plan.powerFacilities(to.site()));
            origins.addAll(plan.regionalRecoveryDonors());
            for(var from:origins){
                if(!plan.municipalFreightOrigin(from,to))continue;
                var barrel=MunicipalStorageRecovery.donorStock(level,state,from);
                if(barrel==null)continue;
                for(int slot=0;slot<barrel.getContainerSize();slot++){
                    var held=barrel.getItem(slot);
                    if(!MunicipalRepairSupply.matches(held,type)||held.getCount()>held.getMaxStackSize())continue;
                    if(bookPublicSupply(server,state,cycle,from,to,barrel,slot,item,false))return true;
                    break;
                }
            }
        }
        // Funded construction now consumes actual public surplus through
        // the same terminal booking and one-parcel custody path. It cannot
        // turn a recipe shortage into an inventory or a simulated arrival.
        for(var request:CityConstructionSupply.requests(level,state,to)){
            var type=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(request.item()));
            var origins=new ArrayList<>(plan.powerFacilities(to.site()));origins.addAll(plan.regionalRecoveryDonors());
            for(var from:origins){
                if(!plan.municipalFreightOrigin(from,to))continue;
                var barrel=MunicipalStorageRecovery.donorStock(level,state,from);if(barrel==null)continue;
                for(int slot=0;slot<barrel.getContainerSize();slot++){
                    var held=barrel.getItem(slot);
                    if(!MunicipalRepairSupply.matches(held,type)||held.getCount()>held.getMaxStackSize())continue;
                    int count=MunicipalRegionalStoneSupply.constructionOffer(level,state,from,to,held,
                            Math.min(request.count(),held.getCount()));if(count<1)continue;
                    var item=new ItemStack(type,count);
                    if(MunicipalSupplyIntake.donationPlan(level,state,to.id(),item)!=null
                            &&bookPublicSupply(server,state,cycle,from,to,barrel,slot,item,false))return true;
                }
            }
        }
        return false;
    }

    /** Reuse the one original parcel, public treasury and actual native
     * source debit for finished hardware, construction inputs and raw leather. */
    private static boolean bookPublicSupply(MinecraftServer server,CityLifeState state,long cycle,
                                            InfrastructurePlan.Facility from,InfrastructurePlan.Facility to,
                                            net.minecraft.world.level.block.entity.BarrelBlockEntity barrel,int slot,ItemStack item,boolean leather){
        var level=server.overworld();
        if(state.reconstructionCommit||state.parcels.size()>=512||from.equals(to)||item.isEmpty()
                ||MunicipalStorageRecovery.donorStock(level,state,from)!=barrel)return false;
        var held=barrel.getItem(slot);
        if(!MunicipalRepairSupply.matches(held,item.getItem())||held.getCount()<item.getCount()
                ||held.getCount()>held.getMaxStackSize())return false;
        var exact=item.save(level.registryAccess()).toString();
        int bytes=exact.getBytes(StandardCharsets.UTF_8).length;
        if(bytes>65_536||state.parcels.values().stream().mapToLong(p->p.item.getBytes(StandardCharsets.UTF_8).length).sum()+bytes>8*1024*1024)return false;
        UUID id=UUID.randomUUID(),actor=new UUID(0,to.countryId()+1L);
        var parcel=new Parcel(id,actor,actor,from.id(),to.id(),exact,cycle);
        parcel.municipalPublicSupply=true;
        if(leather)parcel.municipalRegionalLeather=true;
        state.reconstructionCommit=true;
        try{
            var booked=leather?TransportService.requestMunicipalRegionalLeatherFreight(server,to.countryId(),from.id(),to.id(),id,100):
                    TransportService.requestMunicipalFreight(server,to.countryId(),from.id(),to.id(),id,100);
            if(!booked.ok())return false;
            // Native notification is after the exact same-thread custody
            // and source debit. No new payment owner or inventory.
            parcel.trip=booked.tripId();held.shrink(item.getCount());state.parcels.put(id,parcel);
            state.changed();SocietyServices.changed(server);barrel.setChanged();return true;
        }finally{state.reconstructionCommit=false;}
    }

    /** Existing finite native public reserves only. The separate food
     * economy's leather ledger is not a native barrel, and is not read or
     * materialized here. At most one raw municipal shipment is outstanding. */
    private static void dispatchRegionalLeather(MinecraftServer server,CityLifeState state,long cycle){
        if(!server.isSameThread()||state.reconstructionCommit||state.parcels.size()>=512)return;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||MunicipalRegionalProduction.currentDemand(level,state,plan,Items.LECTERN)==null
                ||state.parcels.values().stream().anyMatch(p->p.municipalRegionalLeather()&&p.status!=ParcelStatus.CLAIMED))return;
        var workshop=plan.repairSupplier().orElse(null);
        if(workshop==null)return;
        var origins=new ArrayList<>(plan.powerFacilities(workshop.site()));origins.addAll(plan.regionalRecoveryDonors());
        // Prefer existing finished stock or a feasible production path only
        // when its original direct municipal delivery can actually be booked.
        // An unreachable reserve must not suppress another viable supplier.
        for(var f:origins){
            if(!plan.municipalFreightOrigin(f,workshop))continue;
            var stock=MunicipalStorageRecovery.donorStock(level,state,f);if(stock==null)continue;
            var held=MunicipalRawSupply.snapshot(stock);
            if((MunicipalRawSupply.count(held,Items.LECTERN)>0
                    ||f.regionalManufacturing()&&MunicipalRegionalProduction.lecternPath(level,f,held))
                    &&TransportService.quoteMunicipalFreight(server,f.countryId(),f.id(),workshop.id(),100).available())return;
        }
        for(var to:plan.regionalRecoveryDonors()){
            if(!to.regionalManufacturing()||!plan.municipalFreightOrigin(to,workshop))continue;
            var receiving=MunicipalStorageRecovery.donorStock(level,state,to);if(receiving==null)continue;
            var before=MunicipalRawSupply.snapshot(receiving);
            int needed=MunicipalRegionalProduction.leatherFreightNeed(level,to,before);
            if(needed<1||needed>3)continue;
            var item=new ItemStack(Items.LEATHER,needed);
            if(MunicipalSupplyIntake.receivingSlot(receiving,before,item)==null)continue;
            for(var from:origins){
                if(from.equals(to)||!plan.municipalFreightOrigin(from,workshop))continue;
                var barrel=MunicipalStorageRecovery.donorStock(level,state,from);if(barrel==null)continue;
                for(int slot=0;slot<barrel.getContainerSize();slot++){
                    var held=barrel.getItem(slot);
                    if(!MunicipalRepairSupply.matches(held,Items.LEATHER)||held.getCount()<needed
                            ||held.getCount()>held.getMaxStackSize())continue;
                    if(bookPublicSupply(server,state,cycle,from,to,barrel,slot,item,true))return;
                    break;
                }
            }
        }
    }

    private static TransportState.ActorKind parcelActor(Parcel parcel){
        return parcel.guildOwned()?TransportState.ActorKind.GUILD:
                parcel.municipalPublicSupply()?TransportState.ActorKind.PUBLIC:TransportState.ActorKind.PLAYER;
    }

    public static void advance(MinecraftServer server,CityLifeState state,long cycle,int budget){
        if(state.reconstructionCommit)return;
        List<Parcel> parcels=new ArrayList<>(state.parcels.values());
        for(int work=0;work<Math.min(Math.clamp(budget,0,16),parcels.size());work++){
            if(state.parcelCursor>=parcels.size())state.parcelCursor=0;
            var parcel=parcels.get(state.parcelCursor++);update(server,state,parcel,cycle);
            if(parcel.guildOwned())unloadGuildCrystals(server,state,parcel,cycle);
            else if(parcel.municipalDonation()||parcel.municipalPublicSupply())unloadMunicipalSupply(server,state,parcel,cycle);
        }
        boolean removed=state.parcels.entrySet().removeIf(e->e.getValue().status==ParcelStatus.CLAIMED&&cycle-e.getValue().completedCycle>30);if(removed)state.changed();
        if(budget>0){
            dispatchMunicipalSupply(server,state,cycle);
            dispatchRegionalLeather(server,state,cycle);
            MunicipalRegionalProduction.advance(server.overworld(),state);
        }
    }
    /** A visible native carrier refers to this existing exact-item escrow;
     * creating the vehicle never copies the item into another inventory. */
    public static boolean carriesParcel(MinecraftServer server,TransportState.Trip trip){
        if(trip==null||trip.terminal()||trip.purpose()!=TransportState.Purpose.FREIGHT)return false;
        // Business cargo remains in the original Food shipment. Its saved
        // attachment and both primary checkpoints authorize the native body;
        // no City parcel or copied ItemStack is created for this service.
        if(trip.actor().kind()==TransportState.ActorKind.BUSINESS)
            return com.huntersandgates.food.NativeRegionalFoodFreight.carriesShipment(server,trip);
        if(trip.actor().kind()!=TransportState.ActorKind.PLAYER&&trip.actor().kind()!=TransportState.ActorKind.GUILD&&trip.actor().kind()!=TransportState.ActorKind.PUBLIC)return false;
        var state=CityLifeService.state(server);if(state==null)return false;
        try{
            var parcel=state.parcel(UUID.fromString(trip.cargo()));
            return parcel!=null&&parcel.status==ParcelStatus.IN_TRANSIT&&parcel.recovery==null&&!parcel.item.isEmpty()
                    &&trip.id().equals(parcel.trip)&&trip.actor().id().equals(parcel.sender)
                    &&trip.actor().kind()==parcelActor(parcel)
                    &&(!parcel.municipalPublicSupply()||trip.origin().equals(parcel.origin)&&trip.destination().equals(parcel.destination));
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
        var tickets=transport.passengers(vehicleId);if(tickets.size()!=1)return false;
        // Food is a different native save owner: attach and save its exact
        // recovery custody before cancelling this original Transport ticket.
        // The bridge also handles a retry after that first save completed.
        if(tickets.getFirst().actor().kind()==TransportState.ActorKind.BUSINESS)
            return com.huntersandgates.food.NativeRegionalFoodFreight.interruptRoadFreight(
                    level,vehicleId,incidentId,generation,nativeData);
        if(!carriesParcel(level.getServer(),tickets.getFirst()))return false;
        var parcel=state.parcel(UUID.fromString(tickets.getFirst().cargo()));
        var attachment=new ParcelRecovery(vehicleId,incidentId,generation);
        if(!transport.interruptPhysicalPublicFreight(vehicleId,TransportService.clock(level.getServer()),nativeData))return false;
        parcel.recovery=attachment;state.changed();SocietyServices.changed(level.getServer());return true;
    }
    private static void update(MinecraftServer server,CityLifeState state,Parcel parcel,long cycle){
        if(parcel.status!=ParcelStatus.IN_TRANSIT)return;
        var trip=TransportService.trip(server,parcel.trip);
        if(trip==null||!trip.cargo().equals(parcel.id.toString())||!trip.actor().id().equals(parcel.sender)||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||trip.actor().kind()!=parcelActor(parcel)
                ||parcel.municipalPublicSupply()&&(!trip.origin().equals(parcel.origin)||!trip.destination().equals(parcel.destination)))return;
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

    /** One existing terminal trip, one ordinary native receiving slot and
     * one escrow receipt. No second sale, wallet, inventory or refund owner. */
    private static void unloadMunicipalSupply(MinecraftServer server,CityLifeState state,Parcel parcel,long cycle){
        if(!server.isSameThread()||state.reconstructionCommit||state.parcel(parcel.id)!=parcel||parcel.guildOwned()
                ||(!parcel.municipalDonation()&&!parcel.municipalPublicSupply())||!parcel.sender.equals(parcel.recipient))return;
        var trip=TransportService.trip(server,parcel.trip);
        if(trip==null||!trip.terminal()||trip.materialized()||trip.actor().kind()!=parcelActor(parcel)
                ||!trip.actor().id().equals(parcel.sender)||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||!trip.cargo().equals(parcel.id.toString())||!trip.origin().equals(parcel.origin)
                ||!trip.destination().equals(parcel.destination))return;
        if(parcel.status==ParcelStatus.CLAIMED){
            TransportService.retireFreight(server,parcel.trip,parcel.id.toString());return;
        }
        boolean returned=parcel.municipalPublicSupply()&&parcel.status==ParcelStatus.RETURNED
                &&trip.status()==TransportState.Status.CANCELLED;
        if(!returned&&(parcel.status!=ParcelStatus.READY||parcel.recovery!=null||trip.status()!=TransportState.Status.ARRIVED))return;
        if(returned)TransportService.claimRefund(server,trip.actor());
        ItemStack stack;
        try{stack=ItemStack.parseOptional(server.overworld().registryAccess(),TagParser.parseTag(parcel.item));}
        catch(Exception unavailable){return;}
        var from=state.property(parcel.origin);var to=state.property(parcel.destination);
        if(from==null||to==null||from.country()!=to.country())return;
        MunicipalSupplyIntake.Donation plan;
        if(parcel.municipalPublicSupply()){
            if(stack.isEmpty()||!MunicipalRepairSupply.matches(stack,stack.getItem())
                    ||(parcel.municipalRegionalLeather()?stack.getItem()!=Items.LEATHER||stack.getCount()<1||stack.getCount()>3:
                        !ConstructionSupplyPolicy.freight(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount()))
                    ||!parcel.sender.equals(new UUID(0,from.country()+1L)))return;
            // Already public material remains public even if the original
            // demand was superseded in transit. A tow at any other terminal
            // never implies that cargo returned to the original source.
            var level=server.overworld();var infrastructure=InfrastructureServer.planFor(level).orElse(null);
            if(!MunicipalPowerService.bound(state,infrastructure))return;
            var source=infrastructure.facility(parcel.destination).orElse(null);
            var workshop=parcel.municipalRegionalLeather()?infrastructure.repairSupplier().orElse(null):source;
            if(workshop==null||!workshop.municipalWorkshopAssetRepair()
                    ||infrastructure.repairSupplier(workshop.site()).filter(workshop::equals).isEmpty())return;
            if(source==null||parcel.municipalRegionalLeather()&&(!source.regionalManufacturing()
                    ||!infrastructure.municipalFreightOrigin(source,workshop)))return;
            var originalDonor=infrastructure.facility(parcel.origin).orElse(null);
            if(!infrastructure.municipalFreightOrigin(originalDonor,workshop)||originalDonor.equals(source))return;
            var target=returned?infrastructure.facility(parcel.collectionFacility()).orElse(null):source;
            if(target==null||target.countryId()!=source.countryId())return;
            var barrel=target.equals(source)?MunicipalRepairSupply.storage(level,state,target)
                    :infrastructure.municipalFreightOrigin(target,workshop)?MunicipalStorageRecovery.donorStock(level,state,target):null;
            if(barrel==null)return;
            plan=MunicipalSupplyIntake.receivingSlot(barrel,MunicipalRawSupply.snapshot(barrel),stack);
        }else plan=MunicipalSupplyIntake.donationPlan(server.overworld(),state,parcel.destination,stack);
        if(plan==null)return;
        String original=parcel.item;var originalStatus=parcel.status;
        state.reconstructionCommit=true;
        try{
            try{plan.barrel().setItem(plan.slot(),plan.expected().copy());}
            finally{
                // The native setter may notify unrelated slots after the
                // exact receiving slot is written. Settle only its receipt.
                if(parcel.status==originalStatus&&parcel.item.equals(original)
                        &&ItemStack.matches(plan.barrel().getItem(plan.slot()),plan.expected())){
                    parcel.item="";parcel.status=ParcelStatus.CLAIMED;parcel.completedCycle=cycle;
                    state.changed();SocietyServices.changed(server);
                }
            }
        }finally{state.reconstructionCommit=false;}
        if(parcel.status==ParcelStatus.CLAIMED)TransportService.retireFreight(server,parcel.trip,parcel.id.toString());
    }

    public static Outcome claim(ServerPlayer actor,UUID id){
        var state=CityLifeService.state(actor.server);var parcel=state==null?null:state.parcel(id);
        if(parcel==null||parcel.guildOwned()||parcel.municipalPublicSupply())return CityLifeService.fail("Parcel not found.");
        if(parcel.municipalDonation()&&state.reconstructionCommit)return CityLifeService.fail("Municipal stock settlement is in progress.");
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
        if(parcel==null||parcel.guildOwned()||parcel.municipalPublicSupply()||!parcel.sender.equals(actor.getUUID())||parcel.status!=ParcelStatus.IN_TRANSIT)return CityLifeService.fail("Only the sender can cancel an undispatched parcel.");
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
