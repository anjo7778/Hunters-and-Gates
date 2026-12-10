package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read-only construction demand for original finite suppliers. A request
 * grants no stock, route, payment or delivery receipt. Existing municipal
 * intake and freight recheck the live demand and own every actual transfer. */
public final class CityConstructionSupply {
    public record Request(String workshop,int country,int city,String item,int count,long maximumUnitPrice){}
    private CityConstructionSupply(){}
    public static List<Request> requests(MinecraftServer server,String workshop){
        if(server==null||!server.isSameThread())return List.of();
        var level=server.overworld();var state=CityLifeService.state(server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit)return List.of();
        var facility=plan.facility(workshop).orElse(null);if(facility==null)return List.of();
        var source=plan.repairSupplier(facility.site()).orElse(null);
        return source==null||!source.id().equals(workshop)?List.of():requests(level,state,source);
    }
    public static List<Request> requests(MinecraftServer server){
        if(server==null||!server.isSameThread())return List.of();
        var level=server.overworld();var state=CityLifeService.state(server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit)return List.of();
        var result=new ArrayList<Request>();
        for(var source:plan.repairSuppliers().stream().sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList()){
            for(var request:requests(level,state,source)){
                result.add(request);if(result.size()==32)return List.copyOf(result);
            }
        }
        return List.copyOf(result);
    }
    static List<Request> requests(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||!CityDevelopment.sourceReady(level,state,source))return List.of();
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return List.of();
        var stock=MunicipalRawSupply.snapshot(barrel);var result=new ArrayList<Request>();
        var targets=targets(level,state,source,stock);
        long budget=Math.max(0,state.publicBalance(source.countryId())-100);
        for(String id:targets.keySet()){
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));if(item==Items.AIR)continue;
            long price=ConstructionSupplyPolicy.price(id);
            if(price<=0)continue;
            int desired=targets.getOrDefault(id,0);
            int missing=Math.max(0,desired-MunicipalRawSupply.count(stock,item));
            int count=(int)Math.min(Math.min(16,missing),budget/price);
            // Do not promise shared or unavailable storage to two deliveries.
            // Actual dispatch additionally permits one outstanding shipment.
            while(count>0&&MunicipalSupplyIntake.receivingSlot(barrel,stock,new ItemStack(item,count))==null)count--;
            if(count>0)result.add(new Request(source.id(),source.countryId(),source.cityId(),id,count,price));
            if(result.size()==16)break;
        }
        return List.copyOf(result);
    }
    /** Standing target, as expected by the original intake subtraction. */
    static int intakeTarget(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,List<ItemStack> stock,String item){
        return targets(level,state,source,stock).getOrDefault(item,0);
    }
    /** The same exact managed work destination authorizes both a standing
     * supply quote and the original regional producer. No claim is made for
     * a changed payer, a carried item, or an unrelated workshop. */
    static CityRepairProcurement.Destination managedRepairDemand(ServerLevel level,CityLifeState state,
            InfrastructurePlan.Facility source,CityLifeState.RepairJob job){
        if(!CityOriginalRepair.managed(job)||job.complete()||job.repairCargo!=null||job.repairPayment!=null)return null;
        var demand=CityRepairProcurement.destination(level,state,job);
        if(demand==null||!source.site().equals(demand.facility().site())
                ||!source.equals(CityRepairProcurement.supplier(level,state,job))
                ||!CityRepairProcurement.payable(state,demand,state.business(source.id()))
                ||!CityRepairProcurement.needsWork(level,demand))return null;
        return demand;
    }
    /** Inspect each local blueprint once per request read, rather than once
     * for every possible ingredient. Only the next real recipe may request
     * raw inputs; finished items retain the original bounded building demand. */
    private static Map<String,Integer> targets(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,List<ItemStack> stock){
        var finished=new LinkedHashMap<String,Integer>();var inputs=new LinkedHashMap<String,Integer>();
        // The workshop still owns a physically removed input even if its
        // original destination was restored or transferred meanwhile. Ask
        // only for the bounded prerequisites that retire that exact receipt.
        var active=state.constructionWorks.get(source.id());
        if(active!=null&&active.phase!=CityLifeState.ConstructionWork.Phase.IDLE)
            MunicipalConcreteSupply.ingredientNeeds(level,state,source,active.product,stock).forEach((item,missing)->{
                var nativeItem=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
                inputs.put(item,Math.min(64,MunicipalRawSupply.count(stock,nativeItem)+missing));
            });
        for(var project:state.developments()){
            if(project.commissioned||!project.supplier.equals(source.id()))continue;
            var target=InfrastructureServer.facility(level,project.facility).orElse(null);if(target==null)continue;
            var steps=DevelopmentBlueprint.steps(target);
            if(project.steps!=steps.size()||!InfrastructureGeneration.developmentClear(level,target,steps,project.cursor,project.repairIndex))continue;
            for(int i=project.cursor;i<steps.size();i++)finished.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
            if(project.repairIndex>=0&&!project.cargoReturn)finished.merge(BuiltInRegistries.ITEM.getKey(steps.get(project.repairIndex).item()).toString(),1,Integer::sum);
            if(project.cargoCount>0)finished.merge(project.cargoItem,-project.cargoCount,Integer::sum);
            int index=project.repairIndex>=0?project.repairIndex:project.cursor;
            if(index>=steps.size()||project.cargoCount>0)continue;
            String product=BuiltInRegistries.ITEM.getKey(steps.get(index).item()).toString();
            MunicipalConcreteSupply.ingredientNeeds(level,state,source,product,stock).forEach((item,missing)->{
                var nativeItem=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
                inputs.merge(item,Math.min(64,MunicipalRawSupply.count(stock,nativeItem)+missing),Math::max);
            });
        }
        // A recorded original-property or road repair has the same finite
        // supplier. Its current native need and its original payer must
        // still be valid; a changed deed cannot create purchasing demand.
        for(var job:state.repairs.values()){
            var demand=managedRepairDemand(level,state,source,job);
            if(demand==null)continue;
            finished.merge(demand.item(),1,Integer::sum);
            if(MunicipalRawSupply.count(stock,demand.required().item())>0)continue;
            MunicipalConcreteSupply.ingredientNeeds(level,state,source,demand.item(),stock).forEach((item,missing)->{
                var nativeItem=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
                inputs.merge(item,Math.min(64,MunicipalRawSupply.count(stock,nativeItem)+missing),Math::max);
            });
        }
        finished.replaceAll((key,count)->Math.max(0,Math.min(64,count)));
        // Current recipe inputs precede later finished-building stock, so
        // the bounded offer list cannot permanently hide the blocking input.
        var ordered=new LinkedHashMap<String,Integer>(inputs);
        finished.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry->ordered.merge(entry.getKey(),entry.getValue(),Math::max));
        return java.util.Collections.unmodifiableMap(ordered);
    }
}
