package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** A repair assignment may process one real registered recipe from its
 * designated supplier's owned native barrel at the original workshop bench.
 * Raw stock and every output remain in the same native chunk inventory. */
final class MunicipalRepairProduction {
    private MunicipalRepairProduction(){}
    record Batch(BarrelBlockEntity barrel,List<ItemStack> before,List<ItemStack> after){}
    static BlockPos bench(InfrastructurePlan.Facility f){
        var b=f.footprint();return new BlockPos(b.minX()+9,f.groundY()+1,b.maxZ()-4);
    }
    private static boolean station(ServerLevel level,InfrastructurePlan.Facility f){
        if(!f.municipalRepairSupplier())return false;
        var p=bench(f);var original=ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
        return original!=null&&original.is(Blocks.CRAFTING_TABLE)&&level.hasChunkAt(p)
                &&level.getBlockState(p).is(Blocks.CRAFTING_TABLE);
    }
    private static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));}
    private static RepairProductionPlan.Slot describe(ItemStack stack,Item input,Item output){
        var kind=RepairProductionPlan.Kind.OTHER;
        if(stack.isEmpty())kind=RepairProductionPlan.Kind.EMPTY;
        else if(stack.getCount()<=64&&stack.getCount()<=stack.getMaxStackSize()){
            if(MunicipalRepairSupply.matches(stack,input))kind=RepairProductionPlan.Kind.RAW;
            else if(MunicipalRepairSupply.matches(stack,output))kind=RepairProductionPlan.Kind.PRODUCT;
        }
        return new RepairProductionPlan.Slot(kind,kind==RepairProductionPlan.Kind.RAW||kind==RepairProductionPlan.Kind.PRODUCT?stack.getCount():0);
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(!level.getServer().isSameThread()||!station(level,source))return null;
        if(MunicipalWaterSupply.WATER.equals(product)){
            if(!MunicipalWaterSupply.needsBucket(level,state,source))return null;
            product=MunicipalWaterSupply.BUCKET;
        }
        var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(spec==null||barrel==null||barrel.getContainerSize()!=27)return null;
        Item input=item(spec.input),output=item(spec.product);
        if(input==Items.AIR||output==Items.AIR||input==output)return null;
        var recipe=level.getServer().getRecipeManager().byKey(ResourceLocation.parse(spec.product)).orElse(null);
        if(recipe==null||!(recipe.value() instanceof CraftingRecipe nativeRecipe)||nativeRecipe.isSpecial())return null;
        var grid=new ArrayList<ItemStack>();
        for(int i=0;i<spec.pattern.length();i++)grid.add(spec.pattern.charAt(i)=='#'?new ItemStack(input):ItemStack.EMPTY);
        var nativeInput=CraftingInput.of(spec.width,spec.height,grid);
        if(!nativeRecipe.matches(nativeInput,level))return null;
        var result=nativeRecipe.assemble(nativeInput,level.registryAccess());
        if(result.isEmpty()||!ItemStack.matches(result,new ItemStack(output,spec.outputCount))
                ||nativeRecipe.getRemainingItems(nativeInput).stream().anyMatch(stack->!stack.isEmpty()))return null;
        List<ItemStack> before=new ArrayList<>();List<RepairProductionPlan.Slot> slots=new ArrayList<>();
        for(int i=0;i<barrel.getContainerSize();i++){
            var stack=barrel.getItem(i).copy();before.add(stack);slots.add(describe(stack,input,output));
        }
        // The procurement owner should collect finished stock first.
        if(slots.stream().anyMatch(s->s.kind()==RepairProductionPlan.Kind.PRODUCT))return null;
        var planned=RepairProductionPlan.plan(spec,slots,Math.min(64,result.getMaxStackSize())).orElse(null);
        if(planned==null)return null;
        var after=new ArrayList<ItemStack>();
        for(int i=0;i<planned.size();i++){
            var slot=planned.get(i);
            after.add(switch(slot.kind()){
                case EMPTY->ItemStack.EMPTY;
                case OTHER->before.get(i);
                case RAW->before.get(i).copyWithCount(slot.count());
                case PRODUCT->result.copyWithCount(slot.count());
            });
        }
        return new Batch(barrel,List.copyOf(before),List.copyOf(after));
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return prepare(level,state,source,product)!=null;
    }
    /** Server-owned demand, ordinary assigned engineer and actual native bench
     * attendance are all required. No client can select an output or input. */
    static boolean produce(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||demand==null||source==null||worker==null)return false;
        var job=demand.job();var company=state.business(source.id());
        if(job.work==RepairWork.WATER_REFILL&&!MunicipalWaterSupply.requested(level,state,demand,source,worker))return false;
        if(state.civilian(worker.id)!=worker||!source.municipalRepairSupplier()||job.complete()||state.repairs.get(job.id)!=job||job.repairCargo!=null
                ||!worker.id.equals(job.repairWorker)||worker.health<16||worker.recoveryUntil>=0||worker.job!=Job.ENGINEER
                ||worker.trip!=null||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING
                ||!source.id().equals(worker.workplace)||!source.id().equals(worker.location)
                ||company==null||!company.employees.contains(worker.id)||!CityRepairCrew.incidentFree(state,worker)
                ||(job.work==RepairWork.WATER_REFILL?!CityRepairProcurement.needsWork(level,demand)
                    :!level.hasChunkAt(demand.position())||!level.getBlockState(demand.position()).isAir()
                    ||level.getBlockEntity(demand.position())!=null)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,bench(source)))return false;
        var batch=prepare(level,state,source,demand.item());
        if(batch==null||MunicipalRepairSupply.storage(level,state,source)!=batch.barrel())return false;
        for(int i=0;i<batch.before().size();i++)
            if(!ItemStack.matches(batch.barrel().getItem(i),batch.before().get(i)))return false;
        // Native barrel slots are all preflighted together on the server thread.
        // Unrelated and custom-component items are never overwritten.
        for(int i=0;i<batch.before().size();i++)
            if(!ItemStack.matches(batch.before().get(i),batch.after().get(i)))batch.barrel().setItem(i,batch.after().get(i).copy());
        batch.barrel().setChanged();state.changed();SocietyServices.changed(level.getServer());return true;
    }
}
