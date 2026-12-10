package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** One original active road assignment can manufacture a missing native tool
 * from actual public stock, at its existing real workshop bench. No initial
 * tool, raw item, replacement timer or tool-specific money account is added. */
final class MunicipalToolProduction {
    private record Batch(BarrelBlockEntity stock,MunicipalToolPlan.Recipe recipe,List<ItemStack> before,List<MunicipalToolPlan.Slot> after,ItemStack output){}
    private MunicipalToolProduction(){}
    private static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));}
    static boolean usableTool(BarrelBlockEntity stock){
        if(stock==null)return false;
        for(int slot=0;slot<stock.getContainerSize();slot++){
            var actual=stock.getItem(slot);if(!actual.is(Items.IRON_PICKAXE)||actual.getCount()!=1||actual.getDamageValue()<0||actual.getDamageValue()>=actual.getMaxDamage())continue;
            var expected=new ItemStack(Items.IRON_PICKAXE);expected.setDamageValue(actual.getDamageValue());
            if(ItemStack.matches(actual,expected))return true;
        }
        return false;
    }
    /** No manufacture for a second biography, finished work, another source,
     * an already held native tool or a source with an ordinary usable spare. */
    static boolean requested(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,Civilian worker){
        if(state==null||job==null||source==null||worker==null||!level.getServer().isSameThread()||state.reconstructionCommit
                ||CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job||job.complete()||job.writing
                ||job.roadAccess==null||job.roadAccess.recovery!=null||job.roadAccess.placed||job.roadAccess.tool!=null||job.roadAccess.uncertain
                ||!MunicipalRoadRepair.valid(level,state,job)||!MunicipalRoadRepair.needsWork(level,job)||MunicipalRoadAccess.geometry(level,state,job)==null
                ||!source.municipalMaterialProcessing()||!source.equals(CityRepairProcurement.supplier(level,state,job.facility)))return false;
        var property=state.property(source.id());var company=state.business(source.id());
        return property!=null&&property.owner.equals(Owner.publicOwner(source.countryId()))&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,source.id())&&company!=null&&company.employees.contains(worker.id)
                &&state.civilian(worker.id)==worker&&worker.id.equals(job.repairWorker)&&worker.job==Job.ENGINEER
                &&worker.health>=16&&worker.recoveryUntil<0&&source.id().equals(worker.workplace)&&CityRepairCrew.incidentFree(state,worker)
                &&(job.roadAccess.carrier==null||worker.id.equals(job.roadAccess.carrier))
                &&(job.repairCargo==null||worker.id.equals(job.repairCargo.carrier())&&source.id().equals(job.repairCargo.supplier()))
                &&!usableTool(MunicipalRepairSupply.storage(level,state,source));
    }
    private static boolean station(ServerLevel level,InfrastructurePlan.Facility source){
        var bench=MunicipalRepairProduction.bench(source);var original=ModernFacilityTemplates.block(source,bench.getX(),bench.getY(),bench.getZ());
        return original!=null&&original.is(Blocks.CRAFTING_TABLE)&&level.hasChunkAt(bench)&&level.getBlockState(bench).is(Blocks.CRAFTING_TABLE);
    }
    private static ItemStack nativeOutput(ServerLevel level,MunicipalToolPlan.Recipe recipe){
        var holder=level.getServer().getRecipeManager().byKey(ResourceLocation.parse(recipe.product)).orElse(null);
        if(holder==null||!(holder.value() instanceof CraftingRecipe nativeRecipe)||nativeRecipe.isSpecial())return ItemStack.EMPTY;
        var slots=new ArrayList<ItemStack>();
        for(char symbol:recipe.pattern.toCharArray())slots.add(symbol=='.'?ItemStack.EMPTY:new ItemStack(item(recipe.symbols.get(symbol))));
        var input=CraftingInput.of(recipe.width,recipe.height,slots);
        if(!nativeRecipe.matches(input,level))return ItemStack.EMPTY;
        var result=nativeRecipe.assemble(input,level.registryAccess());
        if(!ItemStack.matches(result,new ItemStack(item(recipe.product),recipe.count))
                ||nativeRecipe.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))return ItemStack.EMPTY;
        return result;
    }
    private static List<MunicipalToolPlan.Slot> describe(List<ItemStack> stock){
        var slots=new ArrayList<MunicipalToolPlan.Slot>();
        for(var actual:stock){
            if(actual.isEmpty()){slots.add(MunicipalToolPlan.Slot.empty());continue;}
            var expected=new ItemStack(actual.getItem(),actual.getCount());
            if(actual.getCount()<1||actual.getCount()>actual.getMaxStackSize()||actual.getMaxStackSize()>64||!ItemStack.matches(actual,expected)){
                slots.add(MunicipalToolPlan.Slot.other());continue;
            }
            slots.add(new MunicipalToolPlan.Slot(MunicipalToolPlan.Kind.ORDINARY,BuiltInRegistries.ITEM.getKey(actual.getItem()).toString(),actual.getCount(),actual.getMaxStackSize()));
        }
        return List.copyOf(slots);
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!station(level,source))return null;
        var stock=MunicipalRepairSupply.storage(level,state,source);
        if(stock==null||stock.getClass()!=BarrelBlockEntity.class||stock.getContainerSize()!=27||usableTool(stock))return null;
        var before=MunicipalRawSupply.snapshot(stock);var slots=describe(before);var recipe=MunicipalToolPlan.next(slots).orElse(null);if(recipe==null)return null;
        var output=nativeOutput(level,recipe);if(output.isEmpty())return null;
        var after=MunicipalToolPlan.plan(recipe,slots,output.getMaxStackSize()).orElse(null);
        return after==null?null:new Batch(stock,recipe,before,after,output);
    }
    static BlockPos approach(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,Civilian worker){
        if(!requested(level,state,job,source,worker)||worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(source.id()))return null;
        if(prepare(level,state,source)!=null)return MunicipalRepairProduction.bench(source);
        var raw=MunicipalRawSupply.toolingTask(level,state,source);
        return raw==null?MunicipalRepairProduction.bench(source):raw.position();
    }
    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,Civilian worker){
        if(!requested(level,state,job,source,worker)||worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(source.id())||worker.routine!=Routine.WORKING)return false;
        var batch=prepare(level,state,source);
        if(batch==null)return MunicipalRawSupply.toolingWork(level,state,job,source,worker);
        Villager body=CityLifeService.transitBody(level,worker.id);
        if(body==null||!body.onGround()||body.isPassenger()||!CityRepairCrew.present(level,body,source,MunicipalRepairProduction.bench(source))
                ||!MunicipalRawSupply.unchanged(batch.stock,batch.before)||!requested(level,state,job,source,worker))return false;
        state.reconstructionCommit=true;
        try{
            // A concrete original vanilla barrel owns these exact plain native
            // stacks. Consume every input before publishing any output. No
            // refund path can reconstruct an input after a native callback.
            for(var ingredient:batch.recipe.ingredients.entrySet()){
                int left=ingredient.getValue();Item input=item(ingredient.getKey());
                for(int slot=0;slot<batch.stock.getContainerSize()&&left>0;slot++){
                    var actual=batch.stock.getItem(slot);if(!MunicipalRepairSupply.matches(actual,input))continue;
                    int used=Math.min(left,actual.getCount());actual.shrink(used);left-=used;
                }
                if(left!=0)throw new IllegalStateException("Original native tooling input changed during guarded consumption");
            }
            int left=batch.output.getCount();
            for(int slot=0;slot<batch.stock.getContainerSize()&&left>0;slot++){
                var actual=batch.stock.getItem(slot);if(!ItemStack.isSameItemSameComponents(actual,batch.output))continue;
                int added=Math.min(left,actual.getMaxStackSize()-actual.getCount());if(added>0){actual.grow(added);left-=added;}
            }
            for(int slot=0;slot<batch.stock.getContainerSize()&&left>0;slot++)if(batch.stock.getItem(slot).isEmpty()){
                int added=Math.min(left,batch.output.getMaxStackSize());batch.stock.setItem(slot,batch.output.copyWithCount(added));left-=added;
            }
            if(left!=0)throw new IllegalStateException("Original native tooling output space changed during guarded publication");
            return true;
        }finally{batch.stock.setChanged();state.reconstructionCommit=false;state.changed();SocietyServices.changed(level.getServer());}
    }
    static int intakeTarget(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered){
        for(var job:state.repairs.values()){
            var worker=state.civilian(job.repairWorker);if(!requested(level,state,job,source,worker))continue;
            var stock=MunicipalRepairSupply.storage(level,state,source);if(stock==null)continue;var slots=describe(MunicipalRawSupply.snapshot(stock));
            if(offered.equals("minecraft:iron_pickaxe"))return 1;
            int raw=Math.max(0,MunicipalRawSupply.toolingInputTarget(level,state,source,offered));
            if(offered.equals("minecraft:iron_ingot"))return Math.max(raw,3);
            if(MunicipalToolPlan.count(slots,"minecraft:stick")>=2)return raw;
            if(offered.equals("minecraft:stick"))return Math.max(raw,2);
            if(MunicipalToolPlan.count(slots,"minecraft:oak_planks")>=2)return raw;
            if(offered.equals("minecraft:oak_planks"))return Math.max(raw,2);
            if(offered.equals("minecraft:oak_log"))return Math.max(raw,1);
            return raw;
        }
        return 0;
    }
}
