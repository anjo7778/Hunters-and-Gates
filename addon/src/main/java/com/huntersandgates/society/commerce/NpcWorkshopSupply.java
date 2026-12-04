package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.*;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Procurement from real funded regional listings; the existing native
 * commerce queue owns the daily purchase decision and every wallet debit.
 * No synthetic offer, item, fuel credit, separate balance or forced chunk load. */
final class NpcWorkshopSupply {
    private static final int MAX_PROBES=4;
    private static ItemStack decode(MinecraftServer server,Lot lot){
        return ItemStack.parseOptional(server.registryAccess(),lot.stack);
    }
    private static ItemStack registered(String id){
        var key=ResourceLocation.parse(id);
        return BuiltInRegistries.ITEM.containsKey(key)?new ItemStack(BuiltInRegistries.ITEM.get(key)):ItemStack.EMPTY;
    }
    static boolean qualified(SocietyHunterProfile worker,NativeStationWorkPlan.Stage stage){
        var result=registered(stage.output());
        var reviewed=EquipmentMarketValue.profile(result).orElse(null);
        return reviewed!=null&&!reviewed.unique()&&!reviewed.grade().discoveryOnly()
            &&worker.professionalReputation>=result.getRarity().ordinal()*15;
    }
    private static boolean specialist(MinecraftServer server,CommerceState state,SocietyHunterProfile worker){
        return WorkshopScheduler.enabled()&&CommerceService.canWork(server,worker)&&CommerceService.canRepair(server,worker)
            &&!WorkshopReservations.working(state,worker.hunterId)&&!NpcRefining.working(state,worker.hunterId)
            &&CommerceService.activeOrders(state,worker.hunterId)==0;
    }
    /** Keep a bounded, useful reserve of actual local inputs, not every
     * purchased duplicate or a finished output that has no further use. */
    static boolean retainReserve(MinecraftServer server,CommerceState state,SocietyHunterProfile worker,Lot lot,ItemStack item){
        if(!WorkshopScheduler.enabled()||worker==null||!CommerceService.canRepair(server,worker)
                ||!WorkshopSupplyCatalog.plain(item))return false;
        var owner=Owner.hunter(worker.hunterId);int region=RegionalFreightService.residence(server,owner);
        if(region<0||!NpcWorkshopAdmission.available(lot,owner,region))return false;
        String id=WorkshopSupplyCatalog.id(item);int required=0;
        for(var stage:WorkshopSupplyCatalog.uses(id))if(qualified(worker,stage)){
            int n=WorkshopSupplySelection.needs(stage,false).getOrDefault(id,0);
            required=Math.max(required,n);
        }
        if(id.equals(WorkshopSupplyCatalog.FUEL))required++;
        if(required==0)return false;
        int held=0;
        for(var prior:state.lots.values()){
            if(prior==lot)return held<required;
            if(!NpcWorkshopAdmission.available(prior,owner,region))continue;
            var actual=decode(server,prior);
            if(WorkshopSupplyCatalog.plain(actual)&&id.equals(WorkshopSupplyCatalog.id(actual)))held+=actual.getCount();
        }
        return false;
    }
    /** Check the exact registered recipe against the copies of actual owned
     * and offered stacks. This preview never assembles or deposits output. */
    private static boolean validPlan(ServerLevel level,HunterSocietySavedData data,CommerceState state,
                                     SocietyHunterProfile worker,WorkshopSupplySelection.Plan proposal,List<ItemStack> owned,
                                     Map<UUID,ItemStack> offered){
        var all=new ArrayList<>(owned);
        for(var offer:proposal.offers()){
            var actual=offered.get(offer.lot());if(actual==null)return false;all.add(actual);
        }
        return validOwnedPlan(level,data,state,worker,proposal.stage(),all,proposal.fuelNeeded());
    }
    /** Read-only exact recipe preflight, shared by procurement and the mode
     * selector. Fuel is removed from a copy before native recipe matching. */
    static boolean validOwnedPlan(ServerLevel level,HunterSocietySavedData data,CommerceState state,
                                  SocietyHunterProfile worker,NativeStationWorkPlan.Stage stage,List<ItemStack> originals,
                                  boolean fuel){
        if(!qualified(worker,stage))return false;
        var stock=new ArrayList<ItemStack>();ItemStack pattern=ItemStack.EMPTY;
        boolean fuelSeparated=!fuel;
        for(var original:originals){
            if(!WorkshopSupplyCatalog.plain(original))continue;
            var actual=original.copy();var id=WorkshopSupplyCatalog.id(actual);
            if(!fuelSeparated&&id.equals(WorkshopSupplyCatalog.FUEL)){
                actual.shrink(1);fuelSeparated=true;
                if(actual.isEmpty())continue;
            }
            if(id.equals(stage.pattern())&&pattern.isEmpty()&&actual.getCount()==1)pattern=actual.copy();
            else if(stage.inputs().contains(id)){
                if(stock.size()>=NativeStationWorkPlan.MAX_STOCK_LOTS)return false;
                stock.add(actual);
            }
        }
        var recipe=ResourceLocation.parse(stage.recipe());
        if(!fuelSeparated||NativeStationWorkPlan.plan(level,recipe,stock,pattern).isEmpty())return false;
        var quote=NativeIndustrialContext.quote(level.getServer(),data,state,worker,recipe,registered(stage.output()));
        return quote.key()!=null&&state.canReserveProduction(quote.key());
    }
    /** Called only for one native committed Hunter queue entry per society
     * cycle. A successful purchase is the only operation in this decision. */
    static boolean tryPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                               SocietyHunterProfile worker,RegionalAuctionMarket market,long cycle){
        return tryPurchase(server,data,state,worker,market,cycle,ignored->{});
    }
    /** Explicit diagnostic observer only; never persisted or used to admit a purchase. */
    static boolean tryPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                               SocietyHunterProfile worker,RegionalAuctionMarket market,long cycle,
                               java.util.function.Consumer<String> detail){
        if(!server.isSameThread())return denied(detail,"server-thread");
        if(cycle!=data.getSimulationCycle())return denied(detail,"cycle");
        if(!specialist(server,state,worker))return denied(detail,"specialist");
        if(worker.marketGold<4||worker.presenceEntityId==null)return denied(detail,"wallet-or-presence");
        var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||SocietyServices.nativeData(server)!=data
                ||data.getHunterProfile(worker.hunterId)!=worker)return denied(detail,"native-owner");
        var owner=Owner.hunter(worker.hunterId);
        if(state.lots.values().stream().anyMatch(l->l.status==LotStatus.AUCTION&&owner.equals(l.bidder)
                ||l.status==LotStatus.IN_TRANSIT&&owner.equals(l.owner)))return denied(detail,"outstanding-purchase");
        var level=server.overworld();
        if(!(level.getEntity(worker.presenceEntityId) instanceof HunterEntity actor))
            return denied(detail,"worker-not-visible");
        if(!NpcWorkshopAdmission.eligibleWorker(actor).filter(worker.hunterId::equals).isPresent())
            return denied(detail,"worker-not-eligible");
        var bay=NpcWorkshopAdmission.assignedBay(actor).orElse(null);if(bay==null)return denied(detail,"assigned-bay");
        var stationPos=bay.station();var pylonPos=bay.pylon();
        if(actor.distanceToSqr(stationPos.getX()+.5,stationPos.getY()+.5,stationPos.getZ()+.5)>36D
                ||actor.distanceToSqr(pylonPos.getX()+.5,pylonPos.getY()+.5,pylonPos.getZ()+.5)>36D)return denied(detail,"distance");
        if(!WorkshopCityFurnishing.installed(level,state,bay))return denied(detail,"installation");
        if(WorkshopAccess.denies(level,stationPos,false)||WorkshopAccess.denies(level,pylonPos,false))return denied(detail,"reserved");
        if(!NativeWorkshopIsolation.isolated(level,stationPos,pylonPos,0))return denied(detail,"native-isolation");
        var station=WorkshopMachineCustody.anvil(level,stationPos);
        var pylon=WorkshopMachineCustody.pylon(level,pylonPos);
        if(station==null||pylon==null)return denied(detail,"controller");
        try{
            var raw=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
            if(!(raw instanceof WorkshopGuardedInventory handler))return denied(detail,"station-handler");
            for(int slot=0;slot<handler.getSlots();slot++)if(!handler.getStackInSlot(slot).isEmpty())return denied(detail,"station-slot-"+slot);
            String mode=((Enum<?>)station.getClass().getMethod("mode").invoke(station)).name();
            int mana=((Number)pylon.getClass().getMethod("storedMana").invoke(pylon)).intValue();
            var crystal=registered(WorkshopSupplyCatalog.FUEL);
            var power=pylon.getClass().getMethod("getItemHandler",Direction.class).invoke(pylon,(Object)null);
            boolean fuelAccepted=!crystal.isEmpty()&&power instanceof WorkshopGuardedInventory fuel&&fuel.getSlots()==1
                &&fuel.getStackInSlot(0).isEmpty()&&fuel.insertItem(0,crystal.copy(),true).isEmpty();
            var owned=new ArrayList<ItemStack>();var counts=new HashMap<String,Integer>();
            var listings=new ArrayList<WorkshopSupplySelection.Offer>();var offered=new HashMap<UUID,ItemStack>();
            int region=bay.workplace().country();
            int rejectedRoute=0,rejectedAppraisal=0,rejectedPlain=0,rejectedCustody=0;
            for(var lot:state.lots.values()){
                if(NpcWorkshopAdmission.available(lot,owner,region)){
                    var item=decode(server,lot);
                    if(WorkshopSupplyCatalog.plain(item)){owned.add(item);counts.merge(WorkshopSupplyCatalog.id(item),item.getCount(),Integer::sum);}
                    continue;
                }
                if((lot.status!=LotStatus.AUCTION&&lot.status!=LotStatus.FIXED_PRICE)||lot.owner.equals(owner)
                        ||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null||!lot.pressShop.isEmpty()
                        ||lot.equipped||lot.workshopFor!=null||lot.refining!=null||lot.refiningFor!=null
                        ||!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null
                        ||cycle<lot.openedCycle||cycle>=lot.endsCycle||lot.stockCountry<0){rejectedCustody++;continue;}
                var item=decode(server,lot);if(!WorkshopSupplyCatalog.plain(item)){rejectedPlain++;continue;}
                // Workshop stock requires a proved source location and a
                // lawful local/regional route, never a global unlocated lot.
                var route=RegionalFreightService.checkBid(server,lot,owner);
                if(!route.allowed()||!route.regional()){rejectedRoute++;continue;}
                long price=lot.status==LotStatus.FIXED_PRICE?lot.reserve:CommerceRules.nextBid(lot.reserve,lot.bid);
                long appraisal=CommerceService.marketValue(item,data);
                if(price<1||appraisal<1||price>CommerceRules.npcBidLimit(worker.marketGold,market.quote(owner,item,appraisal),worker.greed)){rejectedAppraisal++;continue;}
                listings.add(new WorkshopSupplySelection.Offer(lot.id,WorkshopSupplyCatalog.id(item),item.getCount(),price,lot.stockCountry==region));
                offered.put(lot.id,item.copy());
            }
            var qualified=NativeStationWorkPlan.stages().stream().filter(stage->qualified(worker,stage)).toList();
            var proposals=WorkshopSupplySelection.plans(qualified,counts,listings,worker.marketGold/4,mode,mana,fuelAccepted);
            detail.accept("mode="+mode+", mana="+mana+", fuelAccepted="+fuelAccepted+", qualified="+qualified.size()
                +", owned="+owned.size()+", eligibleOffers="+listings.size()+", proposals="+proposals.size()
                +", rejectedCustody="+rejectedCustody+", rejectedPlain="+rejectedPlain+", rejectedRoute="+rejectedRoute
                +", rejectedAppraisal="+rejectedAppraisal);
            // No item owner identifiers or private data; bounded list of public registered IDs.
            if(listings.size()<=8)detail.accept("eligibleInputs="+listings.stream().map(o->o.item()+" x"+o.count()).toList());
            var cursor=WorkshopScheduler.supplyCursor(server,worker.hunterId);
            for(var plan:cursor.window(proposals,p->p.stage().recipe(),MAX_PROBES)){
                cursor.examined(plan.stage().recipe());
                if(!validPlan(level,data,state,worker,plan,owned,offered)){
                    detail.accept("native-plan-denied:"+plan.stage().recipe());continue;
                }
                if(plan.offers().isEmpty())return denied(detail,"already-supplied:"+plan.stage().recipe());
                var next=plan.offers().getFirst();
                var result=CommerceService.purchaseWorkshopSupplyResult(server,data,state,worker,next,offered.get(next.lot()),cycle);
                detail.accept("escrow:"+plan.stage().recipe()+":"+result.message());
                return result.ok();
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            return denied(detail,"native-api:"+incompatible.getClass().getSimpleName());
        }
        return denied(detail,"no-admitted-proposal");
    }
    private static boolean denied(java.util.function.Consumer<String> detail,String reason){
        detail.accept(reason);return false;
    }
    private NpcWorkshopSupply(){}
}
