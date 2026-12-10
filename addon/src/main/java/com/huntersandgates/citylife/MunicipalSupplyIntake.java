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
 * all settlement. Only existing repair, funded development or plant demand can
 * authorize a bounded purchase. */
public final class MunicipalSupplyIntake {
    private MunicipalSupplyIntake(){}
    public record Quote(boolean available,String item,int count,long total,String message){}
    private record Sale(Quote quote,CityLifeState state,InfrastructurePlan.Facility source,
                        BarrelBlockEntity barrel,ItemStack held,List<ItemStack> before,List<ItemStack> after){}
    private static Quote unavailable(String reason){return new Quote(false,"",0,0,reason);}

    static boolean enabled(InfrastructurePlan plan){
        return plan!=null&&(plan.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalStructuralRepairPilot)
                ||plan.allPowerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalOperatingUtilities));
    }
    /** On newly versioned public stock, do not allow a seller to immediately
     * take the paid item back through the ordinary native container menu.
     * Private property and earlier template policies are not changed. */
    static boolean managedLocker(ServerLevel level,CityLifeState state,InfrastructurePlan plan,BlockPos pos){
        if(!enabled(plan))return false;
        var f=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
        if(f==null||!(f.municipalStructuralRepairPilot()||f.municipalOperatingUtilities()||f.municipalRepairSupplier())
                ||!MunicipalRepairSupply.locker(f).equals(pos))return false;
        // Preserve the reservation even before Society registration completes.
        var p=state==null?null:state.property(f.id());
        return p==null||p.owner().equals(Owner.publicOwner(f.countryId()));
    }
    private static int demand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                              List<ItemStack> stock,ItemStack held,String item){
        // Tool admission must be the last callback-capable decision. Later
        // recipe probes for unrelated work could otherwise invalidate the
        // exact finite source that authorized the replacement.
        if("minecraft:iron_pickaxe".equals(item))return replacementToolDemand(level,state,source,item);
        int finished=0,inputTarget=0,inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(job.complete()||job.repairCargo!=null)continue;
            var d=CityRepairProcurement.destination(level,state,job);
            if(d==null||!CityRepairProcurement.supplied(d.facility())||!source.site().equals(d.facility().site())
                    ||!CityRepairProcurement.needsWork(level,d)||!CityRepairProcurement.canReceive(level,state,d)
                    ||CityRepairProcurement.alreadySupplied(level,state,d))continue;
            int desired=RepairMaterialPolicy.intakeTarget(d.item(),item);
            desired=Math.max(desired,MunicipalRawSupply.smeltingInputDemand(level,state,source,d.item(),item));
            if(MunicipalWaterSupply.WATER.equals(d.item())&&MunicipalWaterSupply.needsBucket(level,state,source))
                desired=Math.max(desired,MunicipalWaterSupply.BUCKET.equals(item)?1
                        :RepairMaterialPolicy.intakeTarget(MunicipalWaterSupply.BUCKET,item));
            if(desired<=0)continue;
            if(item.equals(d.item()))finished+=CityRepairProcurement.missingSupply(level,state,d);
            else if(MunicipalRawSupply.count(stock,d.required().item())==0
                    &&(MunicipalWaterSupply.WATER.equals(d.item())&&MunicipalWaterSupply.BUCKET.equals(item)
                        ||MunicipalRawSupply.processingRecipeAvailable(level,state,source,d.item()))
                    &&!MunicipalRepairProduction.available(level,state,source,d.item())
                    &&MunicipalWaterSupply.task(level,state,source,d.item())==null
                    &&d.equals(CityRepairProcurement.destination(level,state,job))&&CityRepairProcurement.needsWork(level,d))
                inputTarget=Math.max(inputTarget,desired);
        }
        int development=Math.max(CityDevelopment.intakeDemand(level,state,source,item),
                Math.max(MunicipalRepairProduction.developmentInputDemand(level,state,source,item),
                    MunicipalRawSupply.developmentInputDemand(level,state,source,item)));
        int operating=MunicipalPlantOperations.requestedSupply(level,state,source,item);
        int target=Math.max(Math.max(Math.max(Math.min(16,finished),inputTarget),development),operating);
        return Math.max(0,target-MunicipalRawSupply.count(stock,held.getItem()));
    }
    private static boolean repairNeedsIntake(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                             CityRepairProcurement.Destination d){
        return d!=null&&d.job().repairCargo==null&&CityRepairProcurement.supplied(d.facility())
                &&source.site().equals(d.facility().site())&&d.equals(CityRepairProcurement.destination(level,state,d.job()))
                &&CityRepairProcurement.needsWork(level,d)&&CityRepairProcurement.canReceive(level,state,d)
                &&!CityRepairProcurement.alreadySupplied(level,state,d);
    }
    private static int replacementToolDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        int inspected=0;
        for(var job:List.copyOf(state.repairs.values())){
            if(++inspected>256)break;
            var d=CityRepairProcurement.destination(level,state,job);
            if(repairNeedsIntake(level,state,source,d)
                    &&MunicipalRawSupply.replacementToolDemand(level,state,source,d.item(),item)>0
                    &&repairNeedsIntake(level,state,source,d))return 1;
        }
        return Math.max(MunicipalRawSupply.developmentInputDemand(level,state,source,item),
                MunicipalRawSupply.plantToolDemand(level,state,source,item));
    }
    private static boolean sellerPresent(ServerPlayer player,ServerLevel level,InfrastructurePlan.Facility source){
        var terminal=source.terminal();
        return player.serverLevel()==level&&player.isAlive()&&!player.isRemoved()&&!player.isCreative()
                &&!player.isSpectator()&&!TrainingService.active(player)&&level.hasChunkAt(terminal)
                &&level.getBlockState(terminal).is(Blocks.LECTERN)&&player.distanceToSqr(Vec3.atCenterOf(terminal))<=8*8;
    }
    private static Sale prepare(ServerPlayer player,String facility){
        var level=player.serverLevel();
        if(!player.server.isSameThread()||level!=player.server.overworld()||!player.isAlive()||player.isRemoved()
                ||player.isCreative()||player.isSpectator()||TrainingService.active(player))return null;
        var state=CityLifeService.state(player.server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!enabled(plan)||state.reconstructionCommit)return null;
        var source=plan.facility(facility).orElse(null);
        if(source==null||plan.repairSupplierAt(source.site()).filter(source::equals).isEmpty())return null;
        if(!sellerPresent(player,level,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        // Capture the actual offered components before any native recipe
        // callback. A later copy would bless an in-place mutation as an offer.
        var held=player.getMainHandItem().copy();
        if(held.isEmpty()||held.getCount()>held.getMaxStackSize()||!MunicipalRepairSupply.matches(held,held.getItem()))return null;
        String item=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();long unit=RepairMaterialPolicy.intakePrice(item);
        if(unit<=0&&item.equals("minecraft:bucket")&&source.municipalWaterSupplier())unit=6;
        if(unit<=0&&CityDevelopment.intakeDemand(level,state,source,item)>0)unit=CityDevelopment.intakePrice(item);
        if(unit<=0)return null;
        var before=MunicipalRawSupply.snapshot(barrel);
        int needed=demand(level,state,source,before,held,item);
        if(!sellerPresent(player,level,source)||CityLifeService.state(player.server)!=state
                ||InfrastructureServer.planFor(level).orElse(null)!=plan
                ||MunicipalRepairSupply.storage(level,state,source)!=barrel
                ||!MunicipalRawSupply.unchanged(barrel,before)||!ItemStack.matches(player.getMainHandItem(),held))return null;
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
