package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** An admitted repair or development assignment may process one registered
 * recipe from its supplier's owned native barrel at the original workshop bench.
 * Raw stock and every output remain in the same native chunk inventory. */
final class MunicipalRepairProduction {
    private MunicipalRepairProduction(){}
    record Batch(BarrelBlockEntity barrel,List<ItemStack> before,List<ItemStack> reserved,List<ItemStack> after){}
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
    private static RepairProductionPlan.MaterialSlot describe(ItemStack stack,RepairProductionPlan.Specification spec,Item output){
        var kind=RepairProductionPlan.Kind.OTHER;
        String material="";
        if(stack.isEmpty())kind=RepairProductionPlan.Kind.EMPTY;
        else if(stack.getCount()<=64&&stack.getCount()<=stack.getMaxStackSize()){
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if(spec.requirement(id)>0&&MunicipalRepairSupply.matches(stack,stack.getItem())){kind=RepairProductionPlan.Kind.RAW;material=id;}
            else if(MunicipalRepairSupply.matches(stack,output)){kind=RepairProductionPlan.Kind.PRODUCT;material=spec.product();}
        }
        return new RepairProductionPlan.MaterialSlot(kind,material,kind==RepairProductionPlan.Kind.RAW||kind==RepairProductionPlan.Kind.PRODUCT?stack.getCount():0);
    }
    private static ItemStack recipeOutput(ServerLevel level,RepairProductionPlan.Specification spec){
        Item output=item(spec.product());if(output==Items.AIR)return ItemStack.EMPTY;
        var recipe=level.getServer().getRecipeManager().byKey(ResourceLocation.parse(spec.product())).orElse(null);
        if(recipe==null||!(recipe.value() instanceof CraftingRecipe nativeRecipe)||nativeRecipe.isSpecial()
                ||spec.shaped()&&!(nativeRecipe instanceof ShapedRecipe))return ItemStack.EMPTY;
        var grid=new ArrayList<ItemStack>();
        for(var ingredient:spec.grid()){
            if(ingredient.isEmpty()){grid.add(ItemStack.EMPTY);continue;}
            var input=item(ingredient);if(input==Items.AIR||input==output)return ItemStack.EMPTY;
            grid.add(new ItemStack(input));
        }
        var nativeInput=CraftingInput.of(spec.width(),spec.height(),grid);
        if(!nativeRecipe.matches(nativeInput,level))return ItemStack.EMPTY;
        var result=nativeRecipe.assemble(nativeInput,level.registryAccess());
        return result.isEmpty()||!ItemStack.matches(result,new ItemStack(output,spec.outputCount()))
                ||nativeRecipe.getRemainingItems(nativeInput).stream().anyMatch(stack->!stack.isEmpty())?ItemStack.EMPTY:result;
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(state==null||source==null||!level.getServer().isSameThread())return null;
        // Availability is also read during the ordinary reconstruction pass,
        // which already owns this guard. Preserve that caller's ownership.
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{return prepareGuarded(level,state,source,product);}
        finally{state.reconstructionCommit=previous;}
    }
    private static Batch prepareGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return prepareGuarded(level,state,source,product,0);
    }
    private static Batch prepareGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product,int depth){
        if(!station(level,source))return null;
        if(MunicipalWaterSupply.WATER.equals(product)){
            if(!MunicipalWaterSupply.needsBucket(level,state,source))return null;
            product=MunicipalWaterSupply.BUCKET;
        }
        var spec=RepairProductionPlan.specification(product).orElse(null);
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(spec==null||barrel==null||barrel.getContainerSize()!=27)return null;
        Item output=item(spec.product());
        var result=recipeOutput(level,spec);if(result.isEmpty())return null;
        List<ItemStack> before=new ArrayList<>();List<RepairProductionPlan.MaterialSlot> slots=new ArrayList<>();
        for(int i=0;i<barrel.getContainerSize();i++){
            var stack=barrel.getItem(i).copy();before.add(stack);slots.add(describe(stack,spec,output));
        }
        // The procurement owner should collect finished stock first.
        if(depth==0&&slots.stream().anyMatch(s->s.kind()==RepairProductionPlan.Kind.PRODUCT))return null;
        var planned=RepairProductionPlan.plan(spec,slots,Math.min(64,result.getMaxStackSize())).orElse(null);
        if(planned==null){
            // Only the new explicit supplier can prepare a bounded ingredient
            // chain. Every step still consumes actual native stock through its
            // own installed crafting recipe; missing leaves stay missing.
            if(!source.municipalOperatingSupplier()||depth>=3)return null;
            for(var ingredient:spec.ingredients())
                if(MunicipalRawSupply.count(before,item(ingredient.item()))<ingredient.count()
                        &&RepairProductionPlan.specification(ingredient.item()).isPresent()){
                    var next=prepareGuarded(level,state,source,ingredient.item(),depth+1);
                    if(next!=null)return next;
                }
            return null;
        }
        var after=new ArrayList<ItemStack>();var reserved=new ArrayList<ItemStack>();
        for(int i=0;i<before.size();i++){
            after.add(plannedStack(planned.after().get(i),before.get(i),result));
            // Every kind of actual ingredient leaves stock before any result
            // is exposed, including ingredients in later native barrel slots.
            reserved.add(plannedStack(planned.reserved().get(i),before.get(i),result));
        }
        return new Batch(barrel,List.copyOf(before),List.copyOf(reserved),List.copyOf(after));
    }
    private static ItemStack plannedStack(RepairProductionPlan.MaterialSlot slot,ItemStack original,ItemStack result){
        return switch(slot.kind()){
            case EMPTY->ItemStack.EMPTY;case OTHER->original.copy();
            case RAW->original.copyWithCount(slot.count());case PRODUCT->result.copyWithCount(slot.count());
        };
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return prepare(level,state,source,product)!=null;
    }
    /** Intake may bootstrap missing ingredients, but an enum entry alone is
     * not a usable native recipe. This check requires no existing raw stock. */
    static boolean recipeAvailable(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(state==null||source==null||!level.getServer().isSameThread())return false;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            if(MunicipalWaterSupply.WATER.equals(product)){
                if(!MunicipalWaterSupply.needsBucket(level,state,source))return false;
                product=MunicipalWaterSupply.BUCKET;
            }
            var spec=RepairProductionPlan.specification(product).orElse(null);
            return spec!=null&&!recipeOutput(level,spec).isEmpty();
        }finally{state.reconstructionCommit=previous;}
    }
    private static boolean workerAtBench(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Civilian worker){
        if(source==null||worker==null)return false;
        var company=state.business(source.id());
        return source.municipalRepairSupplier()&&state.civilian(worker.id)==worker
                &&worker.health>=16&&worker.recoveryUntil<0&&worker.job==Job.ENGINEER
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&source.id().equals(worker.workplace)&&source.id().equals(worker.location)
                &&company!=null&&company.employees.contains(worker.id)&&CityRepairCrew.incidentFree(state,worker)
                &&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,bench(source));
    }
    private static boolean owned(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Batch batch){
        return MunicipalRepairSupply.storage(level,state,source)==batch.barrel()&&!batch.barrel().isRemoved();
    }
    private static boolean writeSlots(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Batch batch,
                                      List<ItemStack> before,List<ItemStack> after,boolean[] attempted){
        var expected=new ArrayList<>(before);
        for(int i=0;i<expected.size();i++)if(!ItemStack.matches(expected.get(i),after.get(i))){
            if(!owned(level,state,source,batch)||!MunicipalRawSupply.unchanged(batch.barrel(),expected))return false;
            if(attempted!=null)attempted[i]=true;
            batch.barrel().setItem(i,after.get(i).copy());expected.set(i,after.get(i));
        }
        return owned(level,state,source,batch)&&MunicipalRawSupply.unchanged(batch.barrel(),after);
    }
    /** Refund only a verified native state containing no result. A callback
     * that retained output, replaced custody or changed an unrelated item may
     * not recreate consumed ingredients. Rollback itself stays guarded. */
    private static void refundUnpublished(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Batch batch,
                                           boolean[] attempted){
        for(int i=0;i<batch.before().size();i++){
            if(!owned(level,state,source,batch))return;
            var current=MunicipalRawSupply.snapshot(batch.barrel());
            for(int slot=0;slot<current.size();slot++)
                if(!ItemStack.matches(current.get(slot),batch.before().get(slot))
                        &&(!attempted[slot]||!ItemStack.matches(current.get(slot),batch.reserved().get(slot))))return;
            if(attempted[i]&&!ItemStack.matches(current.get(i),batch.before().get(i)))batch.barrel().setItem(i,batch.before().get(i).copy());
        }
        batch.barrel().setChanged();
    }
    /** The caller holds the original reconstruction guard throughout native
     * recipe callbacks, live demand checks, reservation, output and rollback. */
    private static boolean commitGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                         Batch batch,BooleanSupplier demand){
        if(batch==null||!state.reconstructionCommit)return false;
        boolean[] attempted=new boolean[batch.before().size()];
        try{
            if(!demand.getAsBoolean()||!station(level,source)||!owned(level,state,source,batch)
                    ||!MunicipalRawSupply.unchanged(batch.barrel(),batch.before()))return false;
            if(!writeSlots(level,state,source,batch,batch.before(),batch.reserved(),attempted)
                    ||!demand.getAsBoolean()||!station(level,source)
                    ||!writeSlots(level,state,source,batch,batch.reserved(),batch.after(),null)){
                refundUnpublished(level,state,source,batch,attempted);return false;
            }
            batch.barrel().setChanged();return true;
        }catch(RuntimeException|Error failure){
            try{refundUnpublished(level,state,source,batch,attempted);}catch(RuntimeException|Error rollback){failure.addSuppressed(rollback);}
            throw failure;
        }finally{state.changed();SocietyServices.changed(level.getServer());}
    }
    private static boolean repairDemand(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                                        InfrastructurePlan.Facility source,Civilian worker){
        if(demand==null||!workerAtBench(level,state,source,worker))return false;
        var job=demand.job();
        return job.repairCargo==null&&worker.id.equals(job.repairWorker)&&CityRepairProcurement.carriedJob(state,worker)==null
                &&source.equals(CityRepairProcurement.supplier(level,state,demand))&&source.site().equals(demand.facility().site())
                &&demand.equals(CityRepairProcurement.destination(level,state,job))
                &&CityRepairProcurement.needsWork(level,demand)&&!CityRepairProcurement.alreadySupplied(level,state,demand)
                &&CityRepairProcurement.canReceive(level,state,demand)
                &&MunicipalRepairSelection.ready(level,demand.facility(),job)
                &&CityRepairProcurement.payable(state,demand.facility(),state.business(source.id()),demand.item())
                &&(job.work!=RepairWork.WATER_REFILL||MunicipalWaterSupply.needsBucket(level,state,source));
    }
    /** Canonical refill authorization still selects water-container work;
     * prepare maps it to the existing bucket recipe only while water exists. */
    static boolean produce(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()||demand==null||source==null||worker==null)return false;
        if(demand.job().work==RepairWork.WATER_REFILL&&!MunicipalWaterSupply.requested(level,state,demand,source,worker))return false;
        state.reconstructionCommit=true;
        try{
            if(!repairDemand(level,state,demand,source,worker))return false;
            return commitGuarded(level,state,source,prepare(level,state,source,demand.item()),
                    ()->repairDemand(level,state,demand,source,worker));
        }finally{state.reconstructionCommit=false;}
    }
    static String developmentProduct(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                             InfrastructurePlan.Facility source){
        if(project==null||source==null||state.development()!=project||project.commissioned||project.cargoReturn
                ||project.cargoCount!=0||!project.cargoItem.isEmpty()||!project.supplier.equals(source.id()))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!source.equals(plan.repairSupplier().orElse(null)))return null;
        var target=plan.facility(project.facility).orElse(null);var company=state.business(source.id());
        if(target==null||!target.municipalDevelopmentLot()||company==null||company.cash>=CityLifeState.MAX_MONEY)return null;
        var steps=DevelopmentBlueprint.steps(target);int index=project.repairIndex>=0?project.repairIndex:project.cursor;
        if(project.steps!=steps.size()||project.cursor<0||project.cursor>steps.size()||index<0||index>=steps.size()
                ||project.escrow!=DevelopmentPolicy.commitment(project.steps)-project.cursor
                ||project.repairIndex>=0&&state.publicBalance(source.countryId())<1
                ||!InfrastructureGeneration.developmentClear(level,target,steps,project.cursor,project.repairIndex))return null;
        return BuiltInRegistries.ITEM.getKey(steps.get(index).item()).toString();
    }
    /** One direct recipe's standing requirement for the offered ingredient.
     * Intake subtracts actual existing stock. This never creates recursive
     * demand for the ingredients of an absent intermediate material. */
    static int developmentInputDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered){
        if(state==null||source==null||!level.getServer().isSameThread())return 0;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            var project=state.development();String product=developmentProduct(level,state,project,source);
            var spec=RepairProductionPlan.specification(product).orElse(null);
            var stock=MunicipalRepairSupply.storage(level,state,source);
            if(spec==null||stock==null||spec.requirement(offered)==0
                    ||recipeOutput(level,spec).isEmpty()
                    ||MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),item(spec.product()))>0
                    ||MunicipalRepairSupply.storage(level,state,source)!=stock
                    ||!Objects.equals(product,developmentProduct(level,state,project,source)))return 0;
            return spec.requirement(offered);
        }finally{state.reconstructionCommit=previous;}
    }
    static boolean developmentAvailable(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                        InfrastructurePlan.Facility source,String product){
        if(state==null||!level.getServer().isSameThread())return false;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{return product!=null&&product.equals(developmentProduct(level,state,project,source))
                &&prepare(level,state,source,product)!=null;}
        finally{state.reconstructionCommit=previous;}
    }
    private static boolean developmentDemand(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                             InfrastructurePlan.Facility source,Civilian worker,String product){
        return project!=null&&product!=null&&worker!=null&&worker.id.equals(project.worker)
                &&workerAtBench(level,state,source,worker)&&CityDevelopment.eligible(state,worker,state.business(source.id()))
                &&Objects.equals(product,developmentProduct(level,state,project,source));
    }
    /** Processing changes only finite source inventory. The existing pickup,
     * placement, labor escrow and native wage owners keep their later work. */
    static boolean produceDevelopment(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                      InfrastructurePlan.Facility source,Civilian worker,String product){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread())return false;
        state.reconstructionCommit=true;
        try{
            if(!developmentDemand(level,state,project,source,worker,product))return false;
            return commitGuarded(level,state,source,prepare(level,state,source,product),
                    ()->developmentDemand(level,state,project,source,worker,product));
        }finally{state.reconstructionCommit=false;}
    }
}
