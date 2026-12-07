package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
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
        int finished=0,inputTarget=0,inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(job.complete()||job.repairCargo!=null)continue;
            var d=CityRepairProcurement.destination(level,state,job);
            if(d==null||!d.facility().municipalStructuralRepairPilot()||!source.site().equals(d.facility().site())
                    ||!CityRepairProcurement.needsWork(level,d)||MunicipalRepairSupply.storage(level,state,d.facility())==null
                    ||CityRepairProcurement.alreadySupplied(level,state,d))continue;
            int desired=RepairMaterialPolicy.intakeTarget(d.item(),item);
            var spec=RepairProductionPlan.Recipe.find(d.item()).orElse(null);
            // Preserve earlier template quotes. The native ore-supplier
            // policy can account for its actual in-process iron/copper.
            if(source.municipalOreSupplier()&&spec!=null&&!spec.input.equals(item)
                    &&(item.equals("minecraft:raw_iron")||item.equals("minecraft:raw_copper")||item.equals("minecraft:coal")
                        ||item.equals("minecraft:iron_pickaxe")))
                desired=MunicipalRawSupply.intakeTarget(level,state,source,stock,spec,item);
            if(d.item().equals("minecraft:water_bucket")&&MunicipalWaterSupply.bucketNeeded(level,state,source)){
                if(item.equals("minecraft:bucket"))desired=1;
                else desired=Math.max(desired,MunicipalRawSupply.intakeTarget(level,state,source,stock,
                        RepairProductionPlan.Recipe.BUCKET,item));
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
        return Math.max(0,target-MunicipalRawSupply.count(stock,held.getItem()));
    }
    /** A physically missing original lectern may not strand an otherwise
     * intact workshop. Admit only the new asset policy, the actual public
     * stock barrel, a nearby in-person seller and an unobstructed native ray.
     * A foreign replacement or unknown/unloaded terminal is not a loss. */
    private static boolean recoveryCounter(ServerPlayer player,InfrastructurePlan.Facility source,
                                           BarrelBlockEntity barrel){
        var level=player.serverLevel();var terminal=source.terminal();
        var locker=MunicipalRepairSupply.locker(source);
        if(!source.municipalWorkshopAssetRepair()||barrel==null||barrel.isRemoved()
                ||!source.usableBounds().contains(player.position())
                ||!level.hasChunkAt(terminal)||!level.getBlockState(terminal).isAir()
                ||level.getBlockEntity(terminal)!=null
                ||player.distanceToSqr(Vec3.atCenterOf(locker))>5*5)return false;
        var original=ModernFacilityTemplates.block(source,terminal.getX(),terminal.getY(),terminal.getZ());
        if(original==null||!original.is(Blocks.LECTERN))return false;
        var hit=level.clip(new ClipContext(player.getEyePosition(),Vec3.atCenterOf(locker),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(locker);
    }
    public static boolean recoveryCounter(ServerPlayer player,String facility){
        var level=player.serverLevel();
        if(!player.server.isSameThread()||level!=player.server.overworld()||!player.isAlive()||player.isRemoved()
                ||player.isCreative()||player.isSpectator()||TrainingService.active(player))return false;
        var state=CityLifeService.state(player.server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!enabled(plan)||state.reconstructionCommit)return false;
        var source=plan.repairSupplier().orElse(null);
        return source!=null&&source.id().equals(facility)
                &&recoveryCounter(player,source,MunicipalRepairSupply.storage(level,state,source));
    }
    private static Sale prepare(ServerPlayer player,String facility){
        var level=player.serverLevel();
        if(!player.server.isSameThread()||level!=player.server.overworld()||!player.isAlive()||player.isRemoved()
                ||player.isCreative()||player.isSpectator()||TrainingService.active(player))return null;
        var state=CityLifeService.state(player.server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!enabled(plan)||state.reconstructionCommit)return null;
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!source.id().equals(facility))return null;
        var terminal=source.terminal();
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        boolean ordinary=level.hasChunkAt(terminal)&&level.getBlockState(terminal).is(Blocks.LECTERN)
                &&player.distanceToSqr(Vec3.atCenterOf(terminal))<=8*8;
        if(!ordinary&&!recoveryCounter(player,source,barrel))return null;
        var held=player.getMainHandItem();
        if(held.isEmpty()||held.getCount()>held.getMaxStackSize()||!MunicipalRepairSupply.matches(held,held.getItem()))return null;
        String item=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();long unit=RepairMaterialPolicy.intakePrice(item);
        if(unit<=0&&item.equals("minecraft:bucket")&&source.municipalWaterSupplier())unit=6;
        if(unit<=0&&(CityDevelopment.intakeDemand(level,state,source,item)>0
                ||MunicipalWorkshopAssets.intakeDemand(level,state,source,item)>0))unit=CityDevelopment.intakePrice(item);
        if(unit<=0)return null;
        var before=MunicipalRawSupply.snapshot(barrel);
        int needed=demand(level,state,source,before,held,item);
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
        if(sale==null){
            String recovery=MunicipalStockRecovery.instruction(player,facility);
            if(!recovery.isEmpty())return unavailable(recovery);
        }
        return sale==null?unavailable(recoveryCounter(player,facility)
                ?"Hold a needed ordinary material at the original stock barrel. No eligible funded intake quote."
                :"Stand at the public supplier's original terminal holding a needed ordinary material. No eligible funded intake quote."):sale.quote();
    }
    /** Rebuild the offer from live server state. The client cannot choose
     * material, demand, price, payment source or inventory location. */
    public static Outcome sell(ServerPlayer player,String facility,String expectedItem,int expectedCount,long expectedTotal){
        var sale=prepare(player,facility);
        if(sale==null||!sale.quote().item().equals(expectedItem)||sale.quote().count()!=expectedCount
                ||sale.quote().total()!=expectedTotal)return CityLifeService.fail("The original intake quote is unavailable. Refresh the supplier terminal.");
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
