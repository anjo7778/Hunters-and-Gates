package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Finite public material orders use original source barrels, purchase escrow
 * in the existing parcel, original public funds and physically observed road
 * tickets. No abstract delivery, synthetic restock or copied cargo inventory. */
public final class MunicipalRegionalSupply {
    private MunicipalRegionalSupply(){}
    private static boolean supplier(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        return f!=null&&f.municipalDistrictSupplier()&&state.district(f.id())!=null
                &&state.district(f.id()).supplier.equals(f.id())&&MunicipalRepairSupply.storage(level,state,f)!=null;
    }
    private static boolean lawful(MinecraftServer server,int from,int to){
        var saved=CountryServer.data(server);if(!saved.healthy()||from==to)return false;
        var countries=saved.state();
        if(from<0||to<0||from>=countries.config().countryCount()||to>=countries.config().countryCount()
                ||!countries.allowsCrossing(from,to,false)||!countries.allowsCrossing(to,from,false))return false;
        var a=countries.country(from).bounds();var b=countries.country(to).bounds();
        return (a.maxX()==b.minX()||a.minX()==b.maxX())&&Math.max(a.minZ(),b.minZ())<Math.min(a.maxZ(),b.maxZ())
                ||(a.maxZ()==b.minZ()||a.minZ()==b.maxZ())&&Math.max(a.minX(),b.minX())<Math.min(a.maxX(),b.maxX());
    }
    /** Internal booking can name only the exact published unpaid order. */
    public static boolean dispatchCandidate(MinecraftServer server,UUID buyer,String origin,String destination,UUID id){
        if(server==null||!server.isSameThread()||buyer==null||id==null)return false;
        var state=CityLifeService.state(server);var p=state==null?null:state.parcel(id);
        return p!=null&&p.municipalOwned()&&!p.guildOwned()&&!p.commerceOwned()
                &&(p.status==ParcelStatus.IN_TRANSIT&&p.trip==null||p.status==ParcelStatus.RETURNED&&TransportService.trip(server,p.trip)==null)
                &&p.municipal.escrow==p.municipal.price&&p.sender.equals(buyer)&&p.recipient.equals(buyer)
                &&p.municipal.actor().equals(buyer)&&p.transportOrigin().equals(origin)&&p.destination.equals(destination)
                &&!p.item.isEmpty()&&validOrder(server,state,p)&&bookable(server,state,p);
    }
    private static boolean validOrder(MinecraftServer server,CityLifeState state,Parcel p){
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!p.municipalOwned()||p.municipal.escrow!=p.municipal.price)return false;
        var vendor=plan.facility(p.origin).orElse(null);var target=plan.facility(p.destination).orElse(null);
        var stop=plan.facility(p.transportOrigin()).orElse(null);
        return vendor!=null&&target!=null&&vendor.municipalDistrictSupplier()&&target.municipalDistrictSupplier()
                &&state.district(vendor.id())!=null&&state.district(target.id())!=null
                &&state.business(vendor.id())!=null&&target.countryId()==p.municipal.country
                &&vendor.countryId()!=target.countryId()&&p.sender.equals(p.municipal.actor())&&p.recipient.equals(p.sender)
                &&!p.guildOwned()&&!p.commerceOwned()&&stop!=null&&state.property(stop.id())!=null
                &&(stop.id().equals(vendor.id())||stop.kind()==FacilityKind.GARAGE)
                &&plain(level,p.item)!=null;
    }
    private static boolean bookable(MinecraftServer server,CityLifeState state,Parcel p){
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);if(plan==null)return false;
        var stop=plan.facility(p.transportOrigin()).orElse(null);var target=plan.facility(p.destination).orElse(null);
        var property=state.property(p.transportOrigin());
        return stop!=null&&target!=null&&property!=null&&property.owner().equals(Owner.publicOwner(stop.countryId()))&&!property.locked()
                &&supplier(level,state,target)&&InfrastructureServer.isReady(level,stop.id())&&InfrastructureServer.isReady(level,target.id())
                &&(stop.countryId()==target.countryId()||lawful(server,stop.countryId(),target.countryId()));
    }
    /** Existing parcel custody does not depend on distant chunks or an old
     * vendor barrel surviving after its original debit. */
    static boolean carries(MinecraftServer server,CityLifeState state,Parcel p){return validOrder(server,state,p);}
    private static ItemStack plain(ServerLevel level,String item){
        try{
            var stack=ItemStack.parseOptional(level.registryAccess(),TagParser.parseTag(item));
            return stack.isEmpty()||stack.getCount()>16||!MunicipalRepairSupply.matches(stack,stack.getItem())?null:stack;
        }catch(Exception invalid){return null;}
    }
    /** A loaded native source stack is removed once, only after the exact
     * original public account can reserve purchase and actual road fare. */
    public static boolean dispatch(MinecraftServer server,String vendor,String destination,int slot){
        if(server==null||!server.isSameThread())return false;
        var level=server.overworld();var state=CityLifeService.state(server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit||slot<0||state.parcels.size()>=512
                ||state.parcels.values().stream().anyMatch(p->p.municipalOwned()&&p.status!=ParcelStatus.CLAIMED&&p.destination.equals(destination)))return false;
        var source=plan.facility(vendor).orElse(null);var target=plan.facility(destination).orElse(null);
        if(!supplier(level,state,source)||!supplier(level,state,target)||!lawful(server,source.countryId(),target.countryId()))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(slot>=barrel.getContainerSize())return false;
        var offered=barrel.getItem(slot).copy();if(offered.isEmpty()||!MunicipalRepairSupply.matches(offered,offered.getItem()))return false;
        String item=BuiltInRegistries.ITEM.getKey(offered.getItem()).toString();var stock=MunicipalRawSupply.snapshot(barrel);
        int reserve=MunicipalSupplyIntake.target(level,state,source,stock,item);
        int available=Math.max(0,MunicipalRawSupply.count(stock,offered.getItem())-reserve);
        if(available==0)return false;
        var quote=MunicipalSupplyIntake.inboundQuote(level,state,target,offered.copyWithCount(Math.min(offered.getCount(),Math.min(16,available))));
        var company=state.business(vendor);
        if(!quote.available()||company==null)return false;
        long spendable=Math.max(0,state.publicBalance(target.countryId())-100);
        var road=TransportService.quote(server,vendor,destination,spendable,EnumSet.of(TransportState.Mode.FREIGHT_ROAD));
        if(!road.available()||road.legs().stream().anyMatch(r->r.status()!=TransportState.ServiceStatus.READY))return false;
        long unit=quote.total()/quote.count();int quantity=(int)Math.min(quote.count(),Math.max(0,spendable-road.fare())/unit);
        long price=quantity*unit;
        if(quantity<1||company.cash>CityLifeState.MAX_MONEY-price||company.totalSales>CityLifeState.MAX_MONEY-price)return false;
        var cargo=offered.copyWithCount(quantity);String exact=cargo.save(level.registryAccess()).toString();
        int bytes=exact.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if(bytes>65_536||state.parcels.values().stream().mapToLong(p->p.item.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).sum()+bytes>8*1024*1024)return false;
        UUID id=UUID.randomUUID();var order=new MunicipalPurchase(target.countryId(),price,vendor);
        var p=new Parcel(id,order.actor(),order.actor(),vendor,destination,exact,CityLifeService.cycle(server));p.municipal=order;
        long funds=state.publicBalance(order.country);state.reconstructionCommit=true;
        try{
            state.publicFunds.put(order.country,funds-order.price);state.parcels.put(id,p);
            var booked=TransportService.requestMunicipalFreight(server,order.actor(),vendor,destination,id,Math.max(0,state.publicBalance(order.country)-100));
            if(!booked.ok()){state.parcels.remove(id);state.publicFunds.put(order.country,funds);return false;}
            // Booking touches only original transport/Society owners on this
            // server thread, never a native source container or callback.
            p.trip=booked.tripId();barrel.setItem(slot,quantity==offered.getCount()?ItemStack.EMPTY:offered.copyWithCount(offered.getCount()-quantity));barrel.setChanged();
            state.changed();SocietyServices.changed(server);return true;
        }finally{state.reconstructionCommit=false;}
    }
    static void complete(MinecraftServer server,CityLifeState state,Parcel p,long cycle){
        if(!p.municipalOwned()||p.status==ParcelStatus.CLAIMED||state.reconstructionCommit||!validOrder(server,state,p))return;
        var trip=TransportService.trip(server,p.trip);
        if(p.status==ParcelStatus.RETURNED&&trip==null){retry(server,state,p);return;}
        if(trip==null||!trip.terminal()||trip.materialized()||trip.actor().kind()!=TransportState.ActorKind.PUBLIC
                ||!trip.actor().id().equals(p.municipal.actor())||trip.purpose()!=TransportState.Purpose.FREIGHT
                ||!trip.cargo().equals(p.id.toString())||!trip.origin().equals(p.transportOrigin())||!trip.destination().equals(p.destination))return;
        if(p.status==ParcelStatus.RETURNED){
            String reached=p.collectionFacility();
            if(!TransportService.claimRefund(server,trip.actor())&&TransportService.state(server).refund(trip.actor())>0)return;
            if(!TransportService.retireFreight(server,trip.id(),p.id.toString()))return;
            // Keep the original terminal ticket UUID and RETURNED receipt
            // while waiting. Every stopped state remains serializable; only
            // successful rebooking replaces it with a new active ticket.
            p.municipal.stop=reached;
            state.changed();SocietyServices.changed(server);return;
        }
        if(p.status!=ParcelStatus.READY||!p.collectionFacility().equals(p.destination))return;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElseThrow();
        var target=plan.facility(p.destination).orElseThrow();var barrel=MunicipalRepairSupply.storage(level,state,target);
        var company=state.business(p.origin);var stack=plain(level,p.item);
        if(barrel==null||company==null||stack==null||company.cash>CityLifeState.MAX_MONEY-p.municipal.price||company.totalSales>CityLifeState.MAX_MONEY-p.municipal.price)return;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<>(before);if(!MunicipalRawSupply.insert(after,stack))return;
        if(TransportService.state(server).refund(trip.actor())>0&&!TransportService.claimRefund(server,trip.actor()))return;
        state.reconstructionCommit=true;
        try{
            MunicipalRawSupply.commit(barrel,before,after);company.cash+=p.municipal.escrow;company.totalSales+=p.municipal.escrow;
            p.municipal.escrow=0;p.item="";p.status=ParcelStatus.CLAIMED;p.completedCycle=cycle;
            TransportService.retireFreight(server,trip.id(),p.id.toString());state.changed();SocietyServices.changed(server);
        }finally{state.reconstructionCommit=false;}
    }
    /** Rebooking shares the original bounded parcel cursor, rather than
     * issuing route searches for every outstanding order on every pass. */
    private static void retry(MinecraftServer server,CityLifeState state,Parcel p){
        long tick=server.overworld().getGameTime();
        if(p.municipal.lastAttemptTick>=0&&(tick<p.municipal.lastAttemptTick||tick-p.municipal.lastAttemptTick<200))return;
        p.municipal.lastAttemptTick=tick;state.changed();SocietyServices.changed(server);
        if(!bookable(server,state,p))return;
        var booked=TransportService.requestMunicipalFreight(server,p.municipal.actor(),p.transportOrigin(),p.destination,p.id,Math.max(0,state.publicBalance(p.municipal.country)-100));
        if(booked.ok()){p.trip=booked.tripId();p.status=ParcelStatus.IN_TRANSIT;p.completedCycle=-1;p.recovery=null;p.returnFacility=null;state.changed();SocietyServices.changed(server);}
    }
    static void advance(MinecraftServer server,CityLifeState state,long cycle){
        if(state.reconstructionCommit||state.municipalDistricts.isEmpty())return;
        long tick=server.overworld().getGameTime();
        if(tick%200!=0)return;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);if(!MunicipalPowerService.bound(state,plan))return;
        var sources=plan.repairSuppliers();if(sources.isEmpty())return;
        int start=(int)Math.floorMod(tick/200,sources.size());
        for(int i=0;i<Math.min(4,sources.size());i++){
            var target=sources.get((start+i)%sources.size());if(!supplier(level,state,target))continue;
            boolean sent=false;
            for(var source:sources){
                if(source.countryId()==target.countryId()||!supplier(level,state,source)||!lawful(server,source.countryId(),target.countryId()))continue;
                var barrel=MunicipalRepairSupply.storage(level,state,source);
                for(int slot=0;slot<barrel.getContainerSize();slot++)if(dispatch(server,source.id(),target.id(),slot)){sent=true;break;}
                if(sent)break;
            }
        }
    }
}
