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
import net.minecraft.world.item.Items;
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
        if(f==null||!(f.municipalStructuralRepairPilot()||f.municipalRepairSupplier())
                ||!MunicipalRepairSupply.locker(f).equals(pos))return false;
        // Preserve the reservation even before Society registration completes.
        var p=state==null?null:state.property(f.id());
        return p==null||p.owner().equals(Owner.publicOwner(f.countryId()));
    }
    private static int demand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                              List<ItemStack> stock,ItemStack held,String item){
        return Math.max(0,target(level,state,source,stock,item)-MunicipalRawSupply.count(stock,held.getItem()));
    }
    static int target(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,List<ItemStack> stock,String item){
        int finished=0,inputTarget=0,inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(job.complete()||job.repairCargo!=null||job.roadAccess!=null&&job.roadAccess.recovery!=null)continue;
            var d=CityRepairProcurement.destination(level,state,job);
            if(d==null||!d.facility().municipalStructuralRepairPilot()||!source.site().equals(d.facility().site())
                    ||!CityRepairProcurement.needsWork(level,d)||MunicipalRepairSupply.storage(level,state,d.facility())==null
                    ||CityRepairProcurement.alreadySupplied(level,state,d))continue;
            int desired=RepairMaterialPolicy.intakeTarget(d.item(),item);
            desired=Math.max(desired,MunicipalRawSupply.materialInputTarget(level,state,source,d.item(),item));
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
        target=Math.max(target,MunicipalRoadCoverSupply.intakeTarget(level,state,source,item));
        target=Math.max(target,MunicipalToolProduction.intakeTarget(level,state,source,item));
        target=Math.max(target,MunicipalWorkshopAssets.intakeDemand(level,state,source,item));
        target=Math.max(target,MunicipalRepairProduction.developmentInputDemand(level,state,source,item));
        return target;
    }
    static long unitPrice(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        long unit=RepairMaterialPolicy.intakePrice(item);
        if(unit<=0&&item.equals("minecraft:bucket")&&source.municipalWaterSupplier())unit=6;
        if(unit<=0&&(CityDevelopment.intakeDemand(level,state,source,item)>0
                ||MunicipalWorkshopAssets.intakeDemand(level,state,source,item)>0))unit=CityDevelopment.intakePrice(item);
        if(unit<=0&&source.municipalWorkshopAutonomy()&&MunicipalWorkshopAssets.intakeDemand(level,state,source,item)>0)
            unit=MunicipalWorkshopProduction.intakePrice(item);
        if(unit<=0&&source.municipalMaterialProcessing()&&item.equals("minecraft:quartz_block"))unit=2;
        if(unit<=0&&MunicipalToolProduction.intakeTarget(level,state,source,item)>0)unit=switch(item){case "minecraft:iron_pickaxe"->14;case "minecraft:stick"->1;default->0;};
        return unit;
    }
    /** Same finite demand/price/reserve as voluntary terminal intake. The
     * freight owner must supply a real source stack and native road custody. */
    static Quote inboundQuote(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,ItemStack offered){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!level.getServer().isSameThread()||!MunicipalPowerService.bound(state,plan)||!enabled(plan)||state.reconstructionCommit
                ||source==null||!source.municipalDistrictSupplier()||plan.repairSupplier(source.site()).filter(source::equals).isEmpty()
                ||!level.hasChunkAt(source.terminal())||!level.getBlockState(source.terminal()).is(Blocks.LECTERN)
                ||offered.isEmpty()||offered.getCount()>offered.getMaxStackSize()||!MunicipalRepairSupply.matches(offered,offered.getItem()))return unavailable("No original municipal intake demand.");
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return unavailable("Original native stock container unavailable.");
        String item=BuiltInRegistries.ITEM.getKey(offered.getItem()).toString();long unit=unitPrice(level,state,source,item);
        if(unit<=0)return unavailable("No current funded material recipe.");
        int needed=demand(level,state,source,MunicipalRawSupply.snapshot(barrel),offered,item);
        long budget=Math.max(0,state.publicBalance(source.countryId())-100);
        int count=(int)Math.min(Math.min(16,offered.getCount()),Math.min(needed,budget/unit));
        return count<1?unavailable("No current funded material quantity."):new Quote(true,item,count,count*unit,"Original municipal material demand.");
    }
    private static Sale prepare(ServerPlayer player,String facility){
        return prepare(player,facility,false);
    }
    /** A deliberately requested terminal-only fallback. Never treat a missing
     * terminal as general permission to sell at a warehouse. */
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
            if(!player.isShiftKeyDown()||(!player.getMainHandItem().is(net.minecraft.world.item.Items.LECTERN)
                        &&MunicipalWorkshopProduction.intakeDemand(level,state,source,
                            BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString(),true)<=0)
                    ||!CityLifeService.mayUse(player,locker,false)||player.distanceToSqr(Vec3.atCenterOf(locker))>8*8
                    ||!MunicipalWorkshopAssets.terminalRecoveryDemand(level,state,source))return null;
        }else if(!level.hasChunkAt(terminal)||!level.getBlockState(terminal).is(Blocks.LECTERN)
                ||player.distanceToSqr(Vec3.atCenterOf(terminal))>8*8)return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        var held=player.getMainHandItem();
        if(held.isEmpty()||held.getCount()>held.getMaxStackSize()||!MunicipalRepairSupply.matches(held,held.getItem()))return null;
        String item=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();long unit=unitPrice(level,state,source,item);
        if(unit<=0)return null;
        var before=MunicipalRawSupply.snapshot(barrel);
        int needed=emergency&&held.is(Items.LECTERN)?Math.max(0,1-MunicipalRawSupply.count(before,held.getItem()))
                :demand(level,state,source,before,held,item);
        // Preserve a small working treasury reserve and the existing external
        // outflow bound. No second city budget or alternate payment account.
        long budget=Math.max(0,state.publicBalance(source.countryId())-100);
        budget=Math.min(budget,CityLifeState.MAX_MONEY-state.externalOutflow);
        int max=(int)Math.min(Math.min(16,held.getCount()),Math.min(needed,budget/unit));
        for(int count=max;count>0;count--){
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
    /** Server interaction only: crouch-use the exact surviving supplier
     * locker with a plain lectern to sell one missing replacement. The native
     * wallet, quote, reserve and original stock transaction remain unchanged. */
    public static Outcome recoverTerminalStock(ServerPlayer player,String facility){
        var sale=prepare(player,facility,true);
        return sale==null?CityLifeService.fail("No eligible funded emergency terminal replacement."):settle(player,facility,sale);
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
