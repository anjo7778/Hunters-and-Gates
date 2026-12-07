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
    private static ItemStack nativeResult(ServerLevel level,RepairProductionPlan.Recipe spec){
        Item input=item(spec.input),output=item(spec.product);
        if(input==Items.AIR||output==Items.AIR||input==output)return ItemStack.EMPTY;
        var grid=new ArrayList<ItemStack>();
        for(int i=0;i<spec.pattern.length();i++)grid.add(spec.pattern.charAt(i)=='#'?new ItemStack(input):ItemStack.EMPTY);
        return nativeResult(level,spec.product,output,spec.outputCount,CraftingInput.of(spec.width,spec.height,grid));
    }
    private static ItemStack nativeResult(ServerLevel level,String id,Item output,int count,CraftingInput nativeInput){
        var recipe=level.getServer().getRecipeManager().byKey(ResourceLocation.parse(id)).orElse(null);
        if(recipe==null||!(recipe.value() instanceof CraftingRecipe nativeRecipe)||nativeRecipe.isSpecial())return ItemStack.EMPTY;
        if(!nativeRecipe.matches(nativeInput,level))return ItemStack.EMPTY;
        var result=nativeRecipe.assemble(nativeInput,level.registryAccess());
        if(result.isEmpty()||!ItemStack.matches(result,new ItemStack(output,count))
                ||nativeRecipe.getRemainingItems(nativeInput).stream().anyMatch(stack->!stack.isEmpty()))return ItemStack.EMPTY;
        return result;
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return prepare(level,state,source,product,false);
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product,
                                 boolean mergeIntermediate){
        return prepare(level,state,source,RepairProductionPlan.Recipe.find(product).orElse(null),mergeIntermediate);
    }
    private static Batch prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                 RepairProductionPlan.Recipe spec,boolean mergeIntermediate){
        if(!level.getServer().isSameThread()||!station(level,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(spec==null||barrel==null||barrel.getContainerSize()!=27
                ||mergeIntermediate&&spec!=RepairProductionPlan.Recipe.OAK_PLANKS)return null;
        Item input=item(spec.input),output=item(spec.product);
        var result=nativeResult(level,spec);if(result.isEmpty())return null;
        List<ItemStack> before=new ArrayList<>();List<RepairProductionPlan.Slot> slots=new ArrayList<>();
        for(int i=0;i<barrel.getContainerSize();i++){
            var stack=barrel.getItem(i).copy();before.add(stack);slots.add(describe(stack,input,output));
        }
        // Finished work material is collected first. Only the bounded current
        // recipe prerequisite may merge another full native plank batch.
        if(!mergeIntermediate&&slots.stream().anyMatch(s->s.kind()==RepairProductionPlan.Kind.PRODUCT))return null;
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
    /** At most one native batch for an already selected work product. The
     * only prerequisite edge is final oak recipe -> planks -> actual oak log;
     * it cannot inspect later work, recurse, or invent missing raw stock. */
    private static Batch nextBatch(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        var direct=prepare(level,state,source,product);if(direct!=null)return direct;
        var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
        if(spec!=RepairProductionPlan.Recipe.OAK_STAIRS&&spec!=RepairProductionPlan.Recipe.OAK_PLATE
                &&spec!=RepairProductionPlan.Recipe.CRAFTING_TABLE)return null;
        if(nativeResult(level,spec).isEmpty())return null;
        var stock=MunicipalRepairSupply.storage(level,state,source);if(stock==null)return null;
        var held=MunicipalRawSupply.snapshot(stock);
        if(MunicipalRawSupply.count(held,item(spec.product))>0
                ||MunicipalRawSupply.count(held,Items.OAK_PLANKS)>=spec.inputCount)return null;
        return prepare(level,state,source,RepairProductionPlan.Recipe.OAK_PLANKS.product,true);
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return nextBatch(level,state,source,product)!=null;
    }
    private static boolean workerAtBench(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Civilian worker){
        var company=state.business(source.id());
        return source.municipalRepairSupplier()&&state.civilian(worker.id)==worker
                &&worker.health>=16&&worker.recoveryUntil<0&&worker.job==Job.ENGINEER
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&source.id().equals(worker.workplace)&&source.id().equals(worker.location)
                &&company!=null&&company.employees.contains(worker.id)&&CityRepairCrew.incidentFree(state,worker)
                &&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,bench(source));
    }
    /** Commit one fully checked native recipe. The shared reconstruction
     * boundary also excludes synchronous nested repair/development work. */
    private static boolean commit(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Batch batch){
        if(batch==null||state.reconstructionCommit||!station(level,source)
                ||MunicipalRepairSupply.storage(level,state,source)!=batch.barrel()
                ||!MunicipalRawSupply.unchanged(batch.barrel(),batch.before()))return false;
        state.reconstructionCommit=true;
        try{
            MunicipalRawSupply.commit(batch.barrel(),batch.before(),batch.after());
            return true;
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }
    private static boolean repairDemand(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                                        InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||demand==null||source==null||worker==null||!workerAtBench(level,state,source,worker))return false;
        var job=demand.job();
        return job.repairCargo==null&&worker.id.equals(job.repairWorker)
                &&source.equals(CityRepairProcurement.supplier(level,state))
                &&demand.equals(CityRepairProcurement.destination(level,state,job))
                &&CityRepairProcurement.needsWork(level,demand)&&!CityRepairProcurement.alreadySupplied(level,state,demand)
                &&MunicipalRepairSelection.ready(level,demand.facility(),job)
                &&CityRepairProcurement.payable(state,demand.facility(),state.business(source.id()),demand.item());
    }
    /** Server-owned demand, original engineer and actual bench attendance.
     * Paired repairs use their existing native work predicate too. */
    static boolean produce(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        return repairDemand(level,state,demand,source,worker)
                &&commit(level,state,source,nextBatch(level,state,source,demand.item()));
    }
    /** One mixed native lectern recipe, with both inputs reserved together in
     * a private snapshot. A failed match, insufficient second ingredient or
     * lack of output space never changes the live stock. No generic recipe
     * admission or upstream material creation is introduced. */
    private static Batch prepareLectern(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||!station(level,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||barrel.getContainerSize()!=27)return null;
        var before=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(before,Items.LECTERN)>0)return null;
        // Reject corrupt overstacked exact inputs rather than normalizing or
        // consuming them. Other items, including modified inputs, are untouched.
        if(before.stream().anyMatch(s->(MunicipalRepairSupply.matches(s,Items.OAK_SLAB)
                ||MunicipalRepairSupply.matches(s,Items.BOOKSHELF))&&s.getCount()>Math.min(64,s.getMaxStackSize())))return null;
        var grid=CraftingInput.of(3,3,List.of(new ItemStack(Items.OAK_SLAB),new ItemStack(Items.OAK_SLAB),
                new ItemStack(Items.OAK_SLAB),ItemStack.EMPTY,new ItemStack(Items.BOOKSHELF),ItemStack.EMPTY,
                ItemStack.EMPTY,new ItemStack(Items.OAK_SLAB),ItemStack.EMPTY));
        var result=nativeResult(level,"minecraft:lectern",Items.LECTERN,1,grid);
        if(result.isEmpty())return null;
        var after=new ArrayList<>(before);
        if(!MunicipalRawSupply.remove(after,Items.OAK_SLAB,4)
                ||!MunicipalRawSupply.remove(after,Items.BOOKSHELF,1)
                ||!MunicipalRawSupply.insert(after,result))return null;
        return new Batch(barrel,List.copyOf(before),List.copyOf(after));
    }
    /** Only current missing original furnace or intake-terminal hardware
     * may be produced at the surviving original bench. Production is not
     * a courier transaction or a completed repair. */
    private static Batch workshopHardwareBatch(ServerLevel level,CityLifeState state,RepairJob job,
                                              InfrastructurePlan.Facility source){
        if(source==null||!source.municipalWorkshopAssetRepair()||job==null
                ||state.repairs.get(job.id)!=job||job.complete()||job.writing||job.repairCargo!=null
                ||job.work!=RepairWork.RESTORE_BLOCK||job.supportState()||job.paidAhead.contains(job.cursor)
                ||!source.id().equals(job.facility)||state.publicBalance(source.countryId())<1)return null;
        var company=state.business(source.id());
        if(company==null||company.cash>=CityLifeState.MAX_MONEY)return null;
        var original=job.blocks.get(job.cursor);var point=original.position();
        var position=new BlockPos(point.x(),point.y(),point.z());
        var required=MunicipalWorkshopAssets.required(source,position,CityReconstruction.restore(original));
        if(required==null||(required.item()!=Items.FURNACE&&required.item()!=Items.LECTERN)
                ||MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,position,required.replacement()))!=null)
            return null;
        return required.item()==Items.FURNACE
                ?prepare(level,state,source,RepairProductionPlan.Recipe.WORKSHOP_FURNACE,false)
                :prepareLectern(level,state,source);
    }
    static boolean workshopHardwareAvailable(ServerLevel level,CityLifeState state,RepairJob job,
                                              InfrastructurePlan.Facility source){
        return !state.reconstructionCommit&&workshopHardwareBatch(level,state,job,source)!=null;
    }
    /** Called from the bounded reconstruction pass. Reserve the original
     * local engineer, never create a new worker or carry stock to itself. */
    static boolean requestWorkshopHardware(ServerLevel level,CityLifeState state,RepairJob job){
        if(!state.reconstructionCommit)return false;
        var source=CityRepairProcurement.supplier(level,state);
        return workshopHardwareBatch(level,state,job,source)!=null
                &&CityRepairCrew.reserveWorker(level,state,job,state.property(job.facility),state.business(source.id()))!=null;
    }
    private static boolean localWorkshopEngineer(CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,Civilian worker){
        return source!=null&&job!=null&&worker!=null&&state.civilian(worker.id)==worker
                &&worker.id.equals(job.repairWorker)&&worker.trip==null&&worker.destination.isEmpty()
                &&worker.routine==Routine.WORKING&&source.id().equals(worker.location)&&source.id().equals(worker.workplace);
    }
    static CityRepairProcurement.Approach workshopHardwareApproach(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return null;
        var source=CityRepairProcurement.supplier(level,state);
        return localWorkshopEngineer(state,job,source,worker)&&workshopHardwareBatch(level,state,job,source)!=null
                ?new CityRepairProcurement.Approach(source,bench(source)):null;
    }
    static boolean workshopHardwareDuty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return false;
        var source=CityRepairProcurement.supplier(level,state);
        if(!localWorkshopEngineer(state,job,source,worker))return false;
        var batch=workshopHardwareBatch(level,state,job,source);
        if(batch==null)return false;
        if(workerAtBench(level,state,source,worker))commit(level,state,source,batch);
        return true;
    }
    /** A water job can make an empty container only from the registered
     * native iron recipe and while an actual full reservoir exists. */
    static boolean produceWaterContainer(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                                         InfrastructurePlan.Facility source,Civilian worker){
        if(!repairDemand(level,state,demand,source,worker)||!demand.item().equals("minecraft:water_bucket")
                ||!MunicipalWaterSupply.bucketNeeded(level,state,source))return false;
        var stock=MunicipalRepairSupply.storage(level,state,source);
        if(stock==null)return false;
        var held=MunicipalRawSupply.snapshot(stock);
        if(MunicipalRawSupply.count(held,Items.BUCKET)>0||MunicipalRawSupply.count(held,Items.WATER_BUCKET)>0)return false;
        return commit(level,state,source,prepare(level,state,source,"minecraft:bucket"));
    }
    static String developmentProduct(ServerLevel level,CityLifeState state,DevelopmentProject project){
        if(state.reconstructionCommit||project==null||!state.developments().contains(project)||project.commissioned||project.cargoReturn
                ||project.cargoCount!=0)return null;
        var target=com.huntersandgates.city.infrastructure.InfrastructureServer.facility(level,project.facility).orElse(null);
        if(target==null||!target.municipalDevelopmentLot())return null;
        var steps=com.huntersandgates.city.infrastructure.DevelopmentBlueprint.steps(target);
        int index=project.repairIndex>=0?project.repairIndex:project.cursor;
        if(project.steps!=steps.size()||index<0||index>=steps.size()
                ||!com.huntersandgates.city.infrastructure.InfrastructureGeneration.developmentClear(level,target,steps,project.cursor,project.repairIndex))return null;
        return BuiltInRegistries.ITEM.getKey(steps.get(index).item()).toString();
    }
    /** One exact standing raw-input demand for the original next work item.
     * Existing finished material wins; future unavailable recipes grant none. */
    static int developmentInputDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered){
        int demand=0;
        for(var project:state.developments()){
            if(!project.supplier.equals(source.id()))continue;
            String product=developmentProduct(level,state,project);
            var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
            var stock=MunicipalRepairSupply.storage(level,state,source);
            if(spec==null||stock==null||!spec.input.equals(offered)
                    ||MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),item(spec.product))>0)continue;
            demand=Math.max(demand,spec.inputCount);
        }
        return demand;
    }
    /** Construction uses the same native bench and real inventory operation.
     * Processing grants no placement, wage, sale or reduction of labor escrow. */
    static boolean produceDevelopment(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                      InfrastructurePlan.Facility source,Civilian worker,String product){
        if(source==null||worker==null||project==null||!source.id().equals(project.supplier)
                ||!worker.id.equals(project.worker)||!workerAtBench(level,state,source,worker)
                ||!java.util.Objects.equals(product,developmentProduct(level,state,project)))return false;
        return commit(level,state,source,nextBatch(level,state,source,product));
    }
}
