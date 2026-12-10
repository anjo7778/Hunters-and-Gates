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
        var before=List.copyOf(MunicipalRawSupply.snapshot(barrel));
        var after=singleRecipeBatch(level,spec,before,mergeIntermediate);
        return after==null?null:new Batch(barrel,before,after);
    }
    private static List<ItemStack> singleRecipeBatch(ServerLevel level,RepairProductionPlan.Recipe spec,
                                                      List<ItemStack> before,boolean mergeIntermediate){
        Item input=item(spec.input),output=item(spec.product);
        var result=nativeResult(level,spec);if(result.isEmpty())return null;
        var slots=new ArrayList<RepairProductionPlan.Slot>();
        for(var stack:before)slots.add(describe(stack,input,output));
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
        return List.copyOf(after);
    }
    /** At most one native batch for the already selected work product. The
     * original repair recipes retain their priority; construction extends
     * them only through the closed, bounded native material catalog. */
    private static Batch nextBatch(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(product==null)return null;
        var direct=prepare(level,state,source,product);if(direct!=null)return direct;
        var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
        var stock=MunicipalRepairSupply.storage(level,state,source);
        if(stock==null||!station(level,source))return null;
        var held=MunicipalRawSupply.snapshot(stock);
        String preparation=MunicipalConcreteSupply.preparationProduct(level,state,source,product,held);
        if(!product.equals(preparation))return nextBatch(level,state,source,preparation);
        if(spec==RepairProductionPlan.Recipe.OAK_STAIRS||spec==RepairProductionPlan.Recipe.OAK_PLATE
                ||spec==RepairProductionPlan.Recipe.CRAFTING_TABLE){
            if(!nativeResult(level,spec).isEmpty()&&MunicipalRawSupply.count(held,item(spec.product))==0
                    &&MunicipalRawSupply.count(held,Items.OAK_PLANKS)<spec.inputCount){
                var planks=prepare(level,state,source,RepairProductionPlan.Recipe.OAK_PLANKS.product,true);
                if(planks!=null)return planks;
            }
        }
        // Existing reserved workshops use their original native bench. Only
        // a fresh construction policy owns the separate concrete work cell.
        if(MunicipalConstructionRecipes.concrete(item(product))&&!source.municipalConstructionWorkshop())return null;
        var step=MunicipalConstructionRecipes.firstStep(level,product,held);
        return step!=null&&step.kind()==MunicipalConstructionRecipes.Kind.CRAFT
                ?new Batch(stock,step.before(),step.after()):null;
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return nextBatch(level,state,source,product)!=null;
    }
    private static boolean workerAtBench(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Civilian worker){
        return workerAtPoint(level,state,source,worker,bench(source));
    }
    private static boolean workerAtPoint(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                         Civilian worker,BlockPos point){
        var company=state.business(source.id());
        return source.municipalRepairSupplier()&&state.civilian(worker.id)==worker
                &&worker.health>=16&&worker.recoveryUntil<0&&worker.job==Job.ENGINEER
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&source.id().equals(worker.workplace)&&source.id().equals(worker.location)
                &&company!=null&&company.employees.contains(worker.id)&&CityRepairCrew.incidentFree(state,worker)
                &&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,point);
    }
    /** Commit one fully checked native recipe. The shared reconstruction
     * boundary also excludes synchronous nested repair/development work. */
    private static boolean commit(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Batch batch){
        return commit(level,state,source,batch,null);
    }
    private static boolean commit(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                  Batch batch,RepairJob benchJob){
        if(batch==null||state.reconstructionCommit
                ||(benchJob==null?!station(level,source):workshopHardwareRequired(level,state,benchJob,source)!=Items.CRAFTING_TABLE)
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
                &&source.equals(CityRepairProcurement.supplier(level,state,job))
                &&demand.equals(CityRepairProcurement.destination(level,state,job))
                &&CityRepairProcurement.needsWork(level,demand)&&!CityRepairProcurement.alreadySupplied(level,state,demand)
                &&MunicipalRepairSelection.ready(level,demand.facility(),job)
                &&CityRepairProcurement.payable(state,demand,state.business(source.id()));
    }
    /** Server-owned demand, original engineer and actual bench attendance.
     * Paired repairs use their existing native work predicate too. */
    static boolean produce(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        return repairDemand(level,state,demand,source,worker)
                &&commit(level,state,source,nextBatch(level,state,source,demand.item()));
    }
    /** Closed native hardware recipes, used by the separate bounded
     * lectern and emergency reserve planners. Every grid is registered
     * and exact; no arbitrary recipe discovery or general admission. */
    private enum HardwareRecipe {
        PLANKS("oak_planks",Items.OAK_PLANKS,4,1,1,Items.OAK_LOG,null,"#"),
        SLABS("oak_slab",Items.OAK_SLAB,6,3,1,Items.OAK_PLANKS,null,"###"),
        SHELF("bookshelf",Items.BOOKSHELF,1,3,3,Items.OAK_PLANKS,Items.BOOK,"###+++###"),
        PAPER("paper",Items.PAPER,3,3,1,Items.SUGAR_CANE,null,"###"),
        BOOK("book",Items.BOOK,1,2,2,Items.PAPER,Items.LEATHER,"###+"),
        LECTERN("lectern",Items.LECTERN,1,3,3,Items.OAK_SLAB,Items.BOOKSHELF,"###.+..#."),
        BARREL("barrel",Items.BARREL,1,3,3,Items.OAK_PLANKS,Items.OAK_SLAB,"#+##.##+#"),
        STICKS("stick",Items.STICK,4,1,2,Items.OAK_PLANKS,null,"##"),
        IRON_AXE("iron_axe",Items.IRON_AXE,1,2,3,Items.IRON_INGOT,Items.STICK,"###+.+"),
        IRON_PICKAXE("iron_pickaxe",Items.IRON_PICKAXE,1,3,3,Items.IRON_INGOT,Items.STICK,"###.+..+.");
        final String id,pattern;final Item output,primary,secondary;final int count,width,height;
        HardwareRecipe(String id,Item output,int count,int width,int height,Item primary,Item secondary,String pattern){
            this.id="minecraft:"+id;this.output=output;this.count=count;this.width=width;this.height=height;
            this.primary=primary;this.secondary=secondary;this.pattern=pattern;
        }
    }
    /** Plan a single exact batch on a detached snapshot. Failure, including a
     * missing second input or full output inventory, never changes live stock
     * or the caller's snapshot. Modified and unrelated items remain intact. */
    private static List<ItemStack> mixedBatch(ServerLevel level,List<ItemStack> before,HardwareRecipe spec){
        var grid=new ArrayList<ItemStack>();
        var inputs=new java.util.LinkedHashMap<Item,Integer>();
        for(int i=0;i<spec.pattern.length();i++){
            char symbol=spec.pattern.charAt(i);
            Item input=symbol=='#'?spec.primary:symbol=='+'?spec.secondary:null;
            grid.add(input==null?ItemStack.EMPTY:new ItemStack(input));
            if(input!=null)inputs.merge(input,1,Integer::sum);
        }
        if(before.stream().anyMatch(s->!s.isEmpty()&&s.getCount()>Math.min(64,s.getMaxStackSize())
                &&(MunicipalRepairSupply.matches(s,spec.output)
                    ||inputs.keySet().stream().anyMatch(i->MunicipalRepairSupply.matches(s,i)))))return null;
        var result=nativeResult(level,spec.id,spec.output,spec.count,CraftingInput.of(spec.width,spec.height,grid));
        if(result.isEmpty())return null;
        var after=new ArrayList<>(before);
        for(var input:inputs.entrySet())
            if(!MunicipalRawSupply.remove(after,input.getKey(),input.getValue()))return null;
        if(!MunicipalRawSupply.insert(after,result))return null;
        return List.copyOf(after);
    }
    /** Admit only a path that can finish the one current original lectern
     * from stock already held, in a maximum of six native recipe batches.
     * Simulation is read-only; return only the FIRST batch for actual duty.
     * The next invocation re-plans from real stock, never from saved promises.
     * Finished stock wins. Slabs precede shelf; no alternate speculative paths. */
    private static Batch prepareLectern(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||!station(level,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||barrel.getContainerSize()!=27)return null;
        var before=List.copyOf(MunicipalRawSupply.snapshot(barrel));
        var after=terminalFirstBatch(level,before);
        return after==null?null:new Batch(barrel,before,after);
    }
    private static List<ItemStack> terminalFirstBatch(ServerLevel level,List<ItemStack> before){
        return terminalFirstBatch(level,before,false);
    }
    /** Regional work alone can extend the original lectern plan through
     * native paper and book recipes. The local workshop stays unchanged. */
    private static List<ItemStack> terminalFirstBatch(ServerLevel level,List<ItemStack> before,boolean books){
        if(MunicipalRawSupply.count(before,Items.LECTERN)>0)return null;
        List<ItemStack> current=before,first=null;
        // Three log batches, a slab batch, three paper and three book
        // batches, one bookshelf and one lectern: at most twelve batches.
        for(int step=0;step<(books?12:6);step++){
            HardwareRecipe next;
            if(MunicipalRawSupply.count(current,Items.OAK_SLAB)<4)
                next=MunicipalRawSupply.count(current,Items.OAK_PLANKS)>=3?HardwareRecipe.SLABS:HardwareRecipe.PLANKS;
            else if(MunicipalRawSupply.count(current,Items.BOOKSHELF)<1){
                if(MunicipalRawSupply.count(current,Items.BOOK)<3){
                    if(!books||MunicipalRawSupply.count(current,Items.LEATHER)<1)return null;
                    next=MunicipalRawSupply.count(current,Items.PAPER)>=3?HardwareRecipe.BOOK:HardwareRecipe.PAPER;
                }else next=MunicipalRawSupply.count(current,Items.OAK_PLANKS)>=6?HardwareRecipe.SHELF:HardwareRecipe.PLANKS;
            }else next=HardwareRecipe.LECTERN;
            var after=mixedBatch(level,current,next);
            if(after==null)return null;
            if(first==null)first=after;
            if(next==HardwareRecipe.LECTERN)return first;
            current=after;
        }
        return null;
    }
    /** The first batch of a complete finite spare-barrel path. Only the
     * existing reserve recovery owner may use it with actual native station,
     * attendance, current demand and inventory authority. Finished stock wins.
     * A maximum of three logs, one slab batch and one barrel can be needed. */
    static List<ItemStack> reserveBarrelFirstBatch(ServerLevel level,List<ItemStack> before){
        if(!level.getServer().isSameThread()||before.size()!=27
                ||MunicipalRawSupply.count(before,Items.BARREL)>0)return null;
        List<ItemStack> current=before,first=null;
        for(int step=0;step<5;step++){
            int slabs=MunicipalRawSupply.count(current,Items.OAK_SLAB);
            int planks=MunicipalRawSupply.count(current,Items.OAK_PLANKS);
            HardwareRecipe next;
            if(slabs<2)next=planks>=3?HardwareRecipe.SLABS:HardwareRecipe.PLANKS;
            else next=planks>=6?HardwareRecipe.BARREL:HardwareRecipe.PLANKS;
            var after=mixedBatch(level,current,next);
            if(after==null)return null;
            if(first==null)first=after;
            if(next==HardwareRecipe.BARREL)return first;
            current=after;
        }
        return null;
    }
    record TimberToolPath(List<ItemStack> first,List<ItemStack> finished){}
    /** Only the timber owner requests this bounded native tool recipe.
     * Simulate every batch before admitting the first. Existing usable axes
     * are checked separately (including ordinary partly worn tools). */
    static TimberToolPath timberToolPath(ServerLevel level,List<ItemStack> before){
        return toolPath(level,before,HardwareRecipe.IRON_AXE);
    }
    /** Regional mining uses the same finite native tool planner. */
    static TimberToolPath regionalPickaxePath(ServerLevel level,List<ItemStack> before){
        return toolPath(level,before,HardwareRecipe.IRON_PICKAXE);
    }
    private static TimberToolPath toolPath(ServerLevel level,List<ItemStack> before,HardwareRecipe tool){
        if(!level.getServer().isSameThread()||before.size()!=27
                ||MunicipalRawSupply.count(before,Items.IRON_INGOT)<3)return null;
        List<ItemStack> current=before,first=null;
        for(int step=0;step<3;step++){
            HardwareRecipe next=MunicipalRawSupply.count(current,Items.STICK)>=2?tool
                    :MunicipalRawSupply.count(current,Items.OAK_PLANKS)>=2?HardwareRecipe.STICKS:HardwareRecipe.PLANKS;
            var after=mixedBatch(level,current,next);
            if(after==null)return null;
            if(first==null)first=after;
            if(next==tool)return new TimberToolPath(first,after);
            current=after;
        }
        return null;
    }
    /** Only the exact current missing bench can use the native 2x2
     * hand-crafting recipe at the original surviving locker. A detached
     * two-step simulation proves a complete path before making any planks. */
    private static Batch prepareMissingBench(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread())return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||barrel.getContainerSize()!=27)return null;
        var before=List.copyOf(MunicipalRawSupply.snapshot(barrel));
        var first=handBenchFirstBatch(level,before);
        return first==null?null:new Batch(barrel,before,first);
    }
    /** Shared detached proof of one complete native 2x2 replacement path. */
    static List<ItemStack> handBenchFirstBatch(ServerLevel level,List<ItemStack> before){
        if(!level.getServer().isSameThread()||before.size()!=27||MunicipalRawSupply.count(before,Items.CRAFTING_TABLE)>0)return null;
        var direct=singleRecipeBatch(level,RepairProductionPlan.Recipe.CRAFTING_TABLE,before,false);
        if(direct!=null)return direct;
        if(MunicipalRawSupply.count(before,Items.OAK_PLANKS)>=4)return null;
        var planks=singleRecipeBatch(level,RepairProductionPlan.Recipe.OAK_PLANKS,before,true);
        return planks!=null&&singleRecipeBatch(level,RepairProductionPlan.Recipe.CRAFTING_TABLE,planks,false)!=null?planks:null;
    }
    /** Exact closed regional recipe catalogue, using the same native
     * recipe validation as the original workshop. The regional owner
     * separately checks its frozen station and actual employee attendance. */
    static List<ItemStack> regionalHardwareFirstBatch(ServerLevel level,Item type,List<ItemStack> before){
        if(!level.getServer().isSameThread()||before.size()!=27||MunicipalRawSupply.count(before,type)>0)return null;
        if(type==Items.CRAFTING_TABLE)return handBenchFirstBatch(level,before);
        if(type==Items.FURNACE)return singleRecipeBatch(level,RepairProductionPlan.Recipe.WORKSHOP_FURNACE,before,false);
        if(type==Items.LECTERN)return terminalFirstBatch(level,before,true);
        return null;
    }

    /** Staged voluntary book ingredients solve a bootstrap deadlock when
     * a real regional locker starts empty. Only the exact shortfall for
     * ONE current lectern is eligible. A detached proof may simulate other
     * missing paper, leather and up to three logs; it is not live supply.
     * Manufacturing itself still requires all actual ingredients. */
    static int regionalBookContributionNeed(ServerLevel level,List<ItemStack> before,Item offered){
        if(!level.getServer().isSameThread()||before.size()!=27
                ||offered!=Items.SUGAR_CANE&&offered!=Items.PAPER&&offered!=Items.LEATHER
                ||MunicipalRawSupply.count(before,Items.LECTERN)>0
                ||MunicipalRawSupply.count(before,Items.BOOKSHELF)>0
                ||terminalFirstBatch(level,before,true)!=null)return 0;
        int books=Math.max(0,3-MunicipalRawSupply.count(before,Items.BOOK));
        if(books==0)return 0;
        int paperGap=Math.max(0,3*books-MunicipalRawSupply.count(before,Items.PAPER));
        int cane=MunicipalRawSupply.count(before,Items.SUGAR_CANE);
        int needed=offered==Items.LEATHER?Math.max(0,books-MunicipalRawSupply.count(before,Items.LEATHER)):
                offered==Items.PAPER?Math.max(0,paperGap-3*(cane/3)):
                        Math.max(0,3*((paperGap+2)/3)-cane);
        if(needed<=0||needed>(offered==Items.LEATHER?3:9))return 0;
        var projected=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(projected,new ItemStack(offered,needed)))return 0;
        // Only feasibility: no hypothetical material is ever committed.
        int missingLeather=Math.max(0,books-MunicipalRawSupply.count(projected,Items.LEATHER));
        int missingPaper=Math.max(0,3*books-MunicipalRawSupply.count(projected,Items.PAPER)
                -3*(MunicipalRawSupply.count(projected,Items.SUGAR_CANE)/3));
        if(missingLeather>0&&!MunicipalRawSupply.insert(projected,new ItemStack(Items.LEATHER,missingLeather))
                ||missingPaper>0&&!MunicipalRawSupply.insert(projected,new ItemStack(Items.PAPER,missingPaper)))return 0;
        for(int logs=0;logs<=3;logs++){
            var complete=new ArrayList<>(projected);
            if(logs>0&&!MunicipalRawSupply.insert(complete,new ItemStack(Items.OAK_LOG,logs)))continue;
            if(terminalFirstBatch(level,complete,true)!=null)return needed;
        }
        return 0;
    }

    /** Only current missing original workshop hardware may be produced.
     * The bench uses its 2x2 hand recipe at the original locker; furnace
     * terminal and source reservoir require the surviving original bench. Production is not
     * a courier transaction or a completed repair. */
    static Item workshopHardwareRequired(ServerLevel level,CityLifeState state,RepairJob job,
                                                  InfrastructurePlan.Facility source){
        if(source==null||!source.municipalWorkshopAssetRepair()||job==null
                ||state.repairs.get(job.id)!=job||job.complete()||job.writing||job.repairCargo!=null
                ||job.work!=RepairWork.RESTORE_BLOCK||job.supportState()||job.paidAhead.contains(job.cursor)
                ||!source.id().equals(job.facility)||state.publicBalance(source.countryId())<1)return null;
        var company=state.business(source.id());
        if(company==null||company.cash>=CityLifeState.MAX_MONEY)return null;
        var original=job.blocks.get(job.cursor);var point=original.position();
        var position=new BlockPos(point.x(),point.y(),point.z());
        var required=MunicipalRepairSupply.waterReservoir(source,position)
                ?MunicipalRepairSupply.requiredItem(source,position,CityReconstruction.restore(original))
                :MunicipalWorkshopAssets.required(source,position,CityReconstruction.restore(original));
        if(required==null||(required.item()!=Items.FURNACE&&required.item()!=Items.LECTERN
                &&required.item()!=Items.CRAFTING_TABLE&&required.item()!=Items.CAULDRON)
                ||MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,position,required.replacement()))!=null)
            return null;
        return required.item();
    }
    private static Batch workshopHardwareBatch(ServerLevel level,CityLifeState state,RepairJob job,
                                              InfrastructurePlan.Facility source){
        var required=workshopHardwareRequired(level,state,job,source);
        if(required==null)return null;
        if(required==Items.CRAFTING_TABLE)return prepareMissingBench(level,state,source);
        if(required==Items.CAULDRON)return prepare(level,state,source,RepairProductionPlan.Recipe.CISTERN,false);
        return required==Items.FURNACE
                ?prepare(level,state,source,RepairProductionPlan.Recipe.WORKSHOP_FURNACE,false)
                :prepareLectern(level,state,source);
    }
    /** Local reservoir production has no self-courier transaction. Only the
     * current recorded missing source vessel can request the existing finite
     * ore/furnace owner when its actual native iron recipe is short. */
    private static MunicipalRawSupply.Task workshopReservoirRawTask(ServerLevel level,CityLifeState state,
                                                                      RepairJob job,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||workshopHardwareRequired(level,state,job,source)!=Items.CAULDRON
                ||!station(level,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||barrel.getContainerSize()!=27)return null;
        var stock=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(stock,Items.CAULDRON)>0)return null;
        int missing=RepairProductionPlan.Recipe.CISTERN.inputCount-MunicipalRawSupply.count(stock,Items.IRON_INGOT);
        if(missing<=0)return null;
        // Do not start mining for a recipe that cannot accept the missing
        // iron and finish its output in the original native stock.
        var prospective=new ArrayList<>(stock);
        if(!MunicipalRawSupply.insert(prospective,new ItemStack(Items.IRON_INGOT,missing))
                ||singleRecipeBatch(level,RepairProductionPlan.Recipe.CISTERN,prospective,false)==null)return null;
        return MunicipalRawSupply.task(level,state,source,"minecraft:cauldron");
    }
    static String workshopRawStatus(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source){
        if(state.reconstructionCommit)return null;
        var task=workshopReservoirRawTask(level,state,job,source);
        return task==null?null:task.kind()==MunicipalRawSupply.Kind.MINE
                ?"Original reservoir replacement needs finite iron; waiting for actual engineer extraction with the stock tool."
                :"Original reservoir replacement needs iron; actual native furnace cooking and collection required.";
    }
    private static boolean completeHardwarePath(ServerLevel level,Item required,List<ItemStack> stock){
        if(required==Items.FURNACE)return singleRecipeBatch(level,RepairProductionPlan.Recipe.WORKSHOP_FURNACE,stock,false)!=null;
        return required==Items.LECTERN&&terminalFirstBatch(level,stock)!=null;
    }
    /** Local provisional recovery-only quotes, not general market prices.
     * Existing ordinary input prices take precedence; the new three quotes
     * cost no more than the corresponding finished hardware. */
    static long workshopInputPrice(String item){
        return switch(item){
            case "minecraft:cobblestone","minecraft:oak_slab"->1;
            case "minecraft:book"->2;
            case "minecraft:oak_log","minecraft:oak_planks","minecraft:bookshelf"->RepairMaterialPolicy.intakePrice(item);
            default->0;
        };
    }
    /** Admit only the smallest actual offered quantity which turns a blocked
     * current hardware demand into a complete finite recipe path. This is a
     * read-only admission check, never an inventory or labor transaction. */
    static int workshopInputOffer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                  List<ItemStack> stock,ItemStack held){
        if(state==null||state.reconstructionCommit||source==null||!source.municipalWorkshopAssetRepair()
                ||!level.getServer().isSameThread()||!station(level,source)
                ||MunicipalRepairSupply.storage(level,state,source)==null||stock.size()!=27
                ||held.isEmpty()||!MunicipalRepairSupply.matches(held,held.getItem())
                ||held.getCount()>held.getMaxStackSize())return 0;
        var offered=held.getItem();
        int limit=offered==Items.COBBLESTONE?8:offered==Items.OAK_PLANKS?9:offered==Items.OAK_SLAB?4:
                offered==Items.OAK_LOG||offered==Items.BOOK?3:offered==Items.BOOKSHELF?1:0;
        if(limit==0)return 0;
        for(var job:state.repairs.values()){
            var required=workshopHardwareRequired(level,state,job,source);
            if(required==null||required==Items.CRAFTING_TABLE||required==Items.CAULDRON
                    ||(required==Items.FURNACE)!=(offered==Items.COBBLESTONE)
                    ||MunicipalRawSupply.count(stock,required)>0||completeHardwarePath(level,required,stock))continue;
            for(int count=1;count<=Math.min(limit,held.getCount());count++){
                var after=new ArrayList<>(stock);
                if(!MunicipalRawSupply.insert(after,held.copyWithCount(count)))continue;
                if(completeHardwarePath(level,required,after))return count;
            }
        }
        return 0;
    }
    static boolean workshopHardwareAvailable(ServerLevel level,CityLifeState state,RepairJob job,
                                              InfrastructurePlan.Facility source){
        return !state.reconstructionCommit&&workshopHardwareBatch(level,state,job,source)!=null;
    }
    /** The existing handover owner can inspect the same complete finite
     * production path inside reconstruction's guarded reservation pass. */
    static boolean workshopHardwareReadyForHandover(ServerLevel level,CityLifeState state,RepairJob job,
                                                     InfrastructurePlan.Facility source){
        return state.reconstructionCommit&&workshopHardwareBatch(level,state,job,source)!=null;
    }
    /** Reserve ordinary free crew first. Only when unavailable may the
     * existing development owner yield its idle-handed local engineer.
     * No stock or work credit changes during assignment. */
    static boolean requestWorkshopHardware(ServerLevel level,CityLifeState state,RepairJob job){
        if(!state.reconstructionCommit)return false;
        var source=CityRepairProcurement.supplier(level,state,job);
        boolean recipeReady=workshopHardwareBatch(level,state,job,source)!=null;
        if(!recipeReady&&workshopReservoirRawTask(level,state,job,source)==null)return false;
        var company=state.business(source.id());
        return CityRepairCrew.reserveWorker(level,state,job,state.property(job.facility),company)!=null
                ||recipeReady&&CityDevelopment.yieldForWorkshopAssetRepair(level,state,job,company)!=null;
    }
    private static boolean localWorkshopEngineer(CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,Civilian worker){
        return source!=null&&job!=null&&worker!=null&&state.civilian(worker.id)==worker
                &&worker.id.equals(job.repairWorker)&&worker.trip==null&&worker.destination.isEmpty()
                &&worker.routine==Routine.WORKING&&source.id().equals(worker.location)&&source.id().equals(worker.workplace);
    }
    static CityRepairProcurement.Approach workshopHardwareApproach(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return null;
        var source=CityRepairProcurement.supplier(level,state,job);
        if(!localWorkshopEngineer(state,job,source,worker))return null;
        if(workshopHardwareBatch(level,state,job,source)!=null)
            return new CityRepairProcurement.Approach(source,workshopHardwareRequired(level,state,job,source)==Items.CRAFTING_TABLE
                    ?MunicipalRepairSupply.locker(source):bench(source));
        var raw=workshopReservoirRawTask(level,state,job,source);
        return raw==null?null:new CityRepairProcurement.Approach(source,raw.position());
    }
    static boolean workshopHardwareDuty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return false;
        var source=CityRepairProcurement.supplier(level,state,job);
        if(!localWorkshopEngineer(state,job,source,worker))return false;
        var batch=workshopHardwareBatch(level,state,job,source);
        if(batch==null){
            var raw=workshopReservoirRawTask(level,state,job,source);
            if(raw==null)return false;
            if(workerAtPoint(level,state,source,worker,raw.position()))
                MunicipalRawSupply.workWorkshopReservoir(level,state,job,source,worker,raw);
            return true;
        }
        if(workshopHardwareRequired(level,state,job,source)==Items.CRAFTING_TABLE){
            if(workerAtPoint(level,state,source,worker,MunicipalRepairSupply.locker(source)))
                commit(level,state,source,batch,job);
        }else if(workerAtBench(level,state,source,worker))commit(level,state,source,batch);
        return true;
    }
    /** Observe the same native work cadence during actual approach; repeating
     * a tick cannot advance the existing finite mining attendance counter. */
    static void workshopRawAttendance(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return;
        var source=CityRepairProcurement.supplier(level,state,job);
        if(!localWorkshopEngineer(state,job,source,worker)||workshopHardwareBatch(level,state,job,source)!=null)return;
        var raw=workshopReservoirRawTask(level,state,job,source);
        if(raw!=null&&workerAtPoint(level,state,source,worker,raw.position()))
            MunicipalRawSupply.workWorkshopReservoir(level,state,job,source,worker,raw);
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
            var stock=MunicipalRepairSupply.storage(level,state,source);
            if(product==null||stock==null)continue;
            var held=MunicipalRawSupply.snapshot(stock);
            if(MunicipalRawSupply.count(held,item(product))>0)continue;
            // Existing intake callers subtract actual held stock from this
            // standing total. Keep that contract while the shared consumer
            // map exposes shortages directly for bounded freight planning.
            var withoutOffered=new ArrayList<>(held);var offeredItem=item(offered);
            MunicipalRawSupply.remove(withoutOffered,offeredItem,MunicipalRawSupply.count(held,offeredItem));
            var required=MunicipalConcreteSupply.ingredientNeeds(level,state,source,product,withoutOffered).getOrDefault(offered,0);
            demand=Math.max(demand,required);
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
