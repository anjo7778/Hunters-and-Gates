package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Local municipal intake purchases actual voluntarily offered plain items.
 * This is not an upstream NPC mine, automatic freight or a synthetic restock.
 * The existing public account, native player wallet and supplier barrel own
 * all settlement. Only current repair demand can authorize a bounded purchase. */
public final class MunicipalSupplyIntake {
    private MunicipalSupplyIntake(){}
    public record Quote(boolean available,String item,int count,long total,String message){}
    private record Sale(Quote quote,CityLifeState state,InfrastructurePlan.Facility source,
                        BarrelBlockEntity barrel,ItemStack held,List<ItemStack> before,List<ItemStack> after){}
    private static Quote unavailable(String reason){return new Quote(false,"",0,0,reason);}

    static boolean enabled(InfrastructurePlan plan){
        return plan!=null&&plan.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalStructuralRepairPilot);
    }
    /** On newly versioned public stock, do not allow a seller to immediately
     * take the paid item back through the ordinary native container menu.
     * Private property and earlier template policies are not changed. */
    static boolean managedLocker(ServerLevel level,CityLifeState state,InfrastructurePlan plan,BlockPos pos){
        if(!enabled(plan))return false;
        var f=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
        if(f==null||!(f.municipalStructuralRepairPilot()||f.municipalRepairSupplier()||f.regionalRecoveryDonor())
                ||!MunicipalRepairSupply.locker(f).equals(pos))return false;
        // Preserve the reservation even before Society registration completes.
        var p=state==null?null:state.property(f.id());
        return p==null||p.owner().equals(Owner.publicOwner(f.countryId()));
    }
    private static int demand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                              List<ItemStack> stock,ItemStack held,String item){
        int finished=0,inputTarget=0,inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(job.complete()||job.repairCargo!=null)continue;
            var d=CityRepairProcurement.destination(level,state,job);
            if(d==null||!d.facility().municipalStructuralRepairPilot()||!source.site().equals(d.facility().site())
                    ||!CityRepairProcurement.needsWork(level,d)||MunicipalRepairSupply.storage(level,state,d.facility())==null
                    ||CityRepairProcurement.alreadySupplied(level,state,d))continue;
            int desired=RepairMaterialPolicy.intakeTarget(d.item(),item);
            if(d.item().equals("minecraft:water_bucket")&&MunicipalWaterSupply.bucketNeeded(level,state,source)){
                if(item.equals("minecraft:bucket"))desired=1;
                else if(item.equals("minecraft:iron_ingot"))desired=3;
            }
            if(desired<=0)continue;
            if(item.equals(d.item()))finished+=CityRepairProcurement.missingSupply(level,state,d);
            else if(MunicipalRawSupply.count(stock,d.required().item())==0
                    &&!MunicipalRepairProduction.available(level,state,source,d.item())
                    &&MunicipalWaterSupply.task(level,state,source,d.item())==null)
                inputTarget=Math.max(inputTarget,desired);
        }
        int target=Math.max(Math.max(Math.min(16,finished),inputTarget),CityDevelopment.intakeDemand(level,state,source,item));
        target=Math.max(target,MunicipalWorkshopAssets.intakeDemand(level,state,source,item));
        target=Math.max(target,MunicipalRepairProduction.developmentInputDemand(level,state,source,item));
        target=Math.max(target,CityConstructionSupply.intakeTarget(level,state,source,stock,item));
        return Math.max(0,target-MunicipalRawSupply.count(stock,held.getItem()));
    }
    /** Exact current ordinary material demand, with no payment. Freight
     * donations may unload only one whole stack into one native slot. */
    record Donation(BarrelBlockEntity barrel,int slot,ItemStack expected){}
    static Donation donationPlan(ServerLevel level,CityLifeState state,String facility,ItemStack stack){
        if(!level.getServer().isSameThread()||level!=level.getServer().overworld()||state==null||state.reconstructionCommit
                ||stack.isEmpty()||stack.getCount()>Math.min(16,stack.getMaxStackSize())
                ||!MunicipalRepairSupply.matches(stack,stack.getItem()))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!enabled(plan))return null;
        var source=plan.facility(facility).filter(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()||!source.id().equals(facility))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        var before=MunicipalRawSupply.snapshot(barrel);
        String item=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        // Existing ordinary intake policy or exact current workshop hardware;
        // no arbitrary storage, damaged-slot replacement or speculative stock.
        if(RepairMaterialPolicy.intakePrice(item)<=0&&ConstructionSupplyPolicy.price(item)<=0
                &&MunicipalWorkshopAssets.intakeDemand(level,state,source,item)<=0)return null;
        if(demand(level,state,source,before,stack,item)<stack.getCount())return null;
        return receivingSlot(barrel,before,stack);
    }
    /** Exact one-slot deposit for an already owned public shipment. */
    static Donation receivingSlot(BarrelBlockEntity barrel,List<ItemStack> before,ItemStack stack){
        var after=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,stack.copy())||!MunicipalRawSupply.unchanged(barrel,before))return null;
        int slot=-1;
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),after.get(i))){
            if(slot>=0)return null;slot=i;
        }
        return slot<0?null:new Donation(barrel,slot,after.get(slot));
    }

    private static Sale prepare(ServerPlayer player,String facility){
        return prepare(player,facility,false);
    }
    /** Explicit emergency intake for the current original workshop hardware
     * or the exact final missing ingredient of a feasible finite recipe.
     * A missing recorded terminal is never a general warehouse-sale permission. */
    private static Sale prepare(ServerPlayer player,String facility,boolean emergency){
        var level=player.serverLevel();
        if(!player.server.isSameThread()||level!=player.server.overworld()||!player.isAlive()||player.isRemoved()
                ||player.isCreative()||player.isSpectator()||TrainingService.active(player))return null;
        var state=CityLifeService.state(player.server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!enabled(plan)||state.reconstructionCommit)return null;
        var source=plan.facility(facility).filter(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(null);
        if(source==null||!source.id().equals(facility))return null;
        var terminal=source.terminal();
        if(emergency){
            var locker=MunicipalRepairSupply.locker(source);
            if(!player.isShiftKeyDown()
                    ||!CityLifeService.mayUse(player,locker,false)||player.distanceToSqr(Vec3.atCenterOf(locker))>8*8)return null;
        }else if(!level.hasChunkAt(terminal)||!level.getBlockState(terminal).is(Blocks.LECTERN)
                ||player.distanceToSqr(Vec3.atCenterOf(terminal))>8*8)return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        var held=player.getMainHandItem();
        if(held.isEmpty()||held.getCount()>held.getMaxStackSize()||!MunicipalRepairSupply.matches(held,held.getItem()))return null;
        String item=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        var before=MunicipalRawSupply.snapshot(barrel);
        boolean emergencyHardware=emergency&&MunicipalWorkshopAssets.emergencyIntakeDemand(level,state,source,item);
        if(emergency&&!emergencyHardware&&!MunicipalWorkshopAssets.terminalRecoveryPending(level,state,source))return null;
        long unit=RepairMaterialPolicy.intakePrice(item);
        if(unit<=0&&item.equals("minecraft:bucket")&&source.municipalWaterSupplier())unit=6;
        if(unit<=0&&(CityDevelopment.intakeDemand(level,state,source,item)>0
                ||MunicipalWorkshopAssets.intakeDemand(level,state,source,item)>0))unit=CityDevelopment.intakePrice(item);
        if(unit<=0&&!emergency&&(MunicipalRepairProduction.developmentInputDemand(level,state,source,item)>0
                ||CityConstructionSupply.intakeTarget(level,state,source,before,item)>0))
            unit=ConstructionSupplyPolicy.price(item);
        int needed=emergency?emergencyHardware?Math.max(0,1-MunicipalRawSupply.count(before,held.getItem())):0
                :demand(level,state,source,before,held,item);
        boolean exactIngredient=false;
        // Preserve every ordinary and finished-hardware quote. Only when
        // none exists may the scoped last-input path authorize a purchase.
        if(!emergencyHardware&&(needed<=0||unit<=0)){
            unit=MunicipalRepairProduction.workshopInputPrice(item);
            if(unit>0){
                needed=MunicipalRepairProduction.workshopInputOffer(level,state,source,before,held);
                exactIngredient=needed>0;
            }else needed=0;
        }
        if(unit<=0||needed<=0)return null;
        // Preserve a small working treasury reserve and the existing external
        // outflow bound. No second city budget or alternate payment account.
        long budget=Math.max(0,state.publicBalance(source.countryId())-100);
        budget=Math.min(budget,CityLifeState.MAX_MONEY-state.externalOutflow);
        int max=(int)Math.min(Math.min(16,held.getCount()),Math.min(needed,budget/unit));
        // A partial last-ingredient purchase would not unlock the proven
        // recipe. Deny it rather than spending funds on a speculative prefix.
        if(exactIngredient&&max!=needed)return null;
        for(int count=max;count>0;count--){
            if(exactIngredient&&count!=needed)break;
            var after=new ArrayList<>(before);
            if(MunicipalRawSupply.insert(after,held.copyWithCount(count)))
                return new Sale(new Quote(true,item,count,count*unit,"Current municipal work: "+count+" × "+item+" for "+(count*unit)+" gold."),
                        state,source,barrel,held.copy(),List.copyOf(before),List.copyOf(after));
        }
        return null;
    }
    public static Quote quote(ServerPlayer player,String facility){
        var sale=prepare(player,facility);
        return sale==null?unavailable("Stand at the public supplier's original terminal holding a needed ordinary material. No eligible funded intake quote."):sale.quote();
    }
    /** Rebuild the offer from live server state. The client cannot choose
     * material, demand, price, payment source or inventory location. */
    public static Outcome sell(ServerPlayer player,String facility,String expectedItem,int expectedCount,long expectedTotal){
        var sale=prepare(player,facility);
        if(sale==null||!sale.quote().item().equals(expectedItem)||sale.quote().count()!=expectedCount
                ||sale.quote().total()!=expectedTotal)return CityLifeService.fail("The original intake quote is unavailable. Refresh the supplier terminal.");
        return settle(player,facility,sale);
    }
    /** Server interaction only: crouch-use the surviving original locker
     * with the current needed plain hardware or its final missing ingredient
     * while the recorded terminal is missing. Native wallet, reserve and
     * stock transaction are unchanged. */
    public static Outcome recoverTerminalStock(ServerPlayer player,String facility){
        var sale=prepare(player,facility,true);
        return sale==null?CityLifeService.fail("No eligible funded emergency workshop replacement for the current recorded repair."):settle(player,facility,sale);
    }
    private static Outcome settle(ServerPlayer player,String facility,Sale sale){
        int expectedCount=sale.quote().count();long expectedTotal=sale.quote().total();String expectedItem=sale.quote().item();
        var state=sale.state();var country=sale.source().countryId();
        var held=player.getMainHandItem();
        if(!ItemStack.matches(held,sale.held())||MunicipalRepairSupply.storage(player.serverLevel(),state,sale.source())!=sale.barrel()
                ||!MunicipalRawSupply.unchanged(sale.barrel(),sale.before()))
            return CityLifeService.fail("The material or supplier inventory changed.");
        long oldTreasury=state.publicBalance(country),oldOutflow=state.externalOutflow;
        if(!state.spendPublic(country,expectedTotal))return CityLifeService.fail("The original municipal account cannot fund this purchase.");
        if(!PlayerGuildFunds.add(player,expectedTotal)){
            state.publicFunds.put(country,oldTreasury);state.externalOutflow=oldOutflow;state.changed();
            SocietyServices.changed(player.server);
            return CityLifeService.fail("The native wallet cannot receive this payment.");
        }
        // All ordinary denials precede custody mutation. Native inventory,
        // player data and Society persistence remain separate crash domains.
        held.shrink(expectedCount);MunicipalRawSupply.commit(sale.barrel(),sale.before(),sale.after());
        state.changed();SocietyServices.changed(player.server);
        return CityLifeService.ok("Delivered "+expectedCount+" × "+expectedItem+" for "+expectedTotal+" native gold.",facility);
    }
}
