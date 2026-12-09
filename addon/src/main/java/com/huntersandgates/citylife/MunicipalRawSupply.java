package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.city.infrastructure.MunicipalOreYard.Resource;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** One bounded upstream stage for existing repair or development demand. The fresh
 * public ore stockpile has finite authored cells and one actual issued tool.
 * Native loot and native furnace ticking own the outputs, not a supplier timer. */
final class MunicipalRawSupply {
    enum Kind { MINE, FURNACE, WATER }
    record Task(Kind kind,BlockPos position,MunicipalOreYard.Cell cell,Item raw,int need){}
    // The original live demand is only an ephemeral progress key. Loading a
    // saved repair/project restarts observation; no mining clock is persisted.
    private record Mining(Object demand,UUID worker,int cell,ItemStack tool,MunicipalOrePolicy.Work progress){}
    private static final WeakHashMap<ServerLevel,java.util.Map<String,Mining>> WORK=new WeakHashMap<>();
    private MunicipalRawSupply(){}
    private static long oreMask(CityLifeState state,InfrastructurePlan.Facility source){
        return source.municipalOperatingSupplier()?state.municipalOperatingOreMask(source.id()):state.municipalOreMask(source.id());
    }
    private static boolean validOreMask(InfrastructurePlan.Facility source,long mask){
        return source.municipalOperatingSupplier()?MunicipalOrePolicy.validOperatingMask(mask):MunicipalOrePolicy.validMask(mask);
    }
    private static boolean canExtract(InfrastructurePlan.Facility source,long mask,int index){
        return source.municipalOperatingSupplier()?MunicipalOrePolicy.canExtractOperating(mask,index):MunicipalOrePolicy.canExtract(mask,index);
    }

    static List<ItemStack> snapshot(BarrelBlockEntity b){
        var result=new ArrayList<ItemStack>();
        for(int i=0;i<b.getContainerSize();i++)result.add(b.getItem(i).copy());
        return result;
    }
    static int count(List<ItemStack> stock,Item item){
        return stock.stream().filter(s->MunicipalRepairSupply.matches(s,item)).mapToInt(ItemStack::getCount).sum();
    }
    static boolean insert(List<ItemStack> stock,ItemStack incoming){
        if(incoming.isEmpty()||incoming.getCount()>incoming.getMaxStackSize())return false;
        int left=incoming.getCount();
        for(int i=0;i<stock.size()&&left>0;i++){
            var s=stock.get(i);if(!ItemStack.isSameItemSameComponents(s,incoming))continue;
            int n=Math.min(left,Math.max(0,s.getMaxStackSize()-s.getCount()));left-=n;
            if(n>0)stock.set(i,s.copyWithCount(s.getCount()+n));
        }
        for(int i=0;i<stock.size()&&left>0;i++)if(stock.get(i).isEmpty()){
            int n=Math.min(left,incoming.getMaxStackSize());left-=n;stock.set(i,incoming.copyWithCount(n));
        }
        return left==0;
    }
    static boolean unchanged(BarrelBlockEntity barrel,List<ItemStack> before){
        if(barrel.isRemoved()||barrel.getContainerSize()!=before.size())return false;
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(barrel.getItem(i),before.get(i)))return false;
        return true;
    }
    static void commit(BarrelBlockEntity barrel,List<ItemStack> before,List<ItemStack> after){
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),after.get(i)))
            barrel.setItem(i,after.get(i).copy());
        barrel.setChanged();
    }
    private static int toolSlot(List<ItemStack> stock){
        for(int i=0;i<stock.size();i++){
            var tool=stock.get(i);
            if(!tool.is(Items.IRON_PICKAXE)||tool.getCount()!=1||tool.getDamageValue()<0||tool.getDamageValue()>=tool.getMaxDamage())continue;
            var expected=new ItemStack(Items.IRON_PICKAXE);expected.setDamageValue(tool.getDamageValue());
            if(ItemStack.matches(tool,expected))return i;
        }
        return -1;
    }
    private static boolean canReceiveLoot(List<ItemStack> stock,Resource resource){
        return insert(new ArrayList<>(stock),new ItemStack(resource.drop,new ItemStack(resource.drop).getMaxStackSize()));
    }
    private static Task mineTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                 List<ItemStack> stock,Resource resource){
        int tool=toolSlot(stock);
        long mask=oreMask(state,source);
        if(tool<0||!validOreMask(source,mask)||!canReceiveLoot(stock,resource)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return null;
        for(var cell:MunicipalOreYard.cells(source)){
            var pos=cell.position();
            if(cell.resource()!=resource||!canExtract(source,mask,cell.index())||!level.hasChunkAt(pos)
                    ||!level.getWorldBorder().isWithinBounds(pos)
                    ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)
                    ||TrainingService.blocksAt(level,pos)||level.getBlockEntity(pos)!=null)continue;
            var block=level.getBlockState(pos);
            if(block.is(resource.block)&&(!block.requiresCorrectToolForDrops()||stock.get(tool).isCorrectToolForDrops(block)))
                return new Task(Kind.MINE,pos,cell,null,0);
        }
        return null;
    }
    private static FurnaceBlockEntity furnace(ServerLevel level,InfrastructurePlan.Facility source){
        var pos=MunicipalOreYard.furnace(source);
        if(!source.municipalOreSupplier()||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.FURNACE))return null;
        return level.getBlockEntity(pos) instanceof FurnaceBlockEntity f&&!f.isRemoved()?f:null;
    }
    private record BuildingSmelt(Item raw,Item result){}
    private static final List<BuildingSmelt> BUILDING_SMELTS=List.of(
            new BuildingSmelt(Items.QUARTZ_BLOCK,Items.SMOOTH_QUARTZ),
            new BuildingSmelt(Items.STONE,Items.SMOOTH_STONE),
            new BuildingSmelt(Items.SAND,Items.GLASS));
    private record SmeltingDemand(BuildingSmelt recipe,int count){}
    private static BuildingSmelt buildingSmelt(Item result){
        for(var recipe:BUILDING_SMELTS)if(recipe.result()==result)return recipe;
        return null;
    }
    private static Item smelted(Item raw){
        if(raw==Items.RAW_IRON)return Items.IRON_INGOT;
        if(raw==Items.RAW_COPPER)return Items.COPPER_INGOT;
        for(var recipe:BUILDING_SMELTS)if(recipe.raw()==raw)return recipe.result();
        return Items.AIR;
    }
    private static boolean recipe(ServerLevel level,Item raw){
        Item result=smelted(raw);
        if(result==Items.AIR)return false;
        var input=new SingleRecipeInput(new ItemStack(raw));
        var holder=level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,input,level).orElse(null);
        if(holder==null)return false;
        var r=holder.value();var output=r.assemble(input,level.registryAccess());
        return r.matches(input,level)&&ItemStack.matches(output,new ItemStack(result))
                &&r.getCookingTime()>0&&(buildingSmelt(result)==null||r.getCookingTime()==200)
                &&r.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty);
    }
    private static boolean safeMachine(ServerLevel level,FurnaceBlockEntity f){
        var input=f.getItem(0);var fuel=f.getItem(1);var output=f.getItem(2);
        return (input.isEmpty()||smelted(input.getItem())!=Items.AIR&&MunicipalRepairSupply.matches(input,input.getItem())&&recipe(level,input.getItem()))
                &&(fuel.isEmpty()||MunicipalRepairSupply.matches(fuel,Items.COAL))
                &&(output.isEmpty()||(output.is(Items.IRON_INGOT)||output.is(Items.COPPER_INGOT)||buildingSmelt(output.getItem())!=null)
                    &&MunicipalRepairSupply.matches(output,output.getItem()));
    }
    /** Only the demanded material itself or one declared ingredient of its
     * exact current bench recipe. This is a fixed furnace whitelist, not a
     * recursive recipe search or a claim that these raw materials exist. */
    private static SmeltingDemand buildingDemand(ServerLevel level,CityLifeState state,
                                                  InfrastructurePlan.Facility source,String product){
        if(product==null)return null;
        var direct=buildingSmelt(BuiltInRegistries.ITEM.get(ResourceLocation.parse(product)));
        if(direct!=null)return recipe(level,direct.raw())?new SmeltingDemand(direct,1):null;
        var bench=RepairProductionPlan.specification(product).orElse(null);
        if(bench==null||!MunicipalRepairProduction.recipeAvailable(level,state,source,product))return null;
        for(var ingredient:bench.ingredients()){
            var smelt=buildingSmelt(BuiltInRegistries.ITEM.get(ResourceLocation.parse(ingredient.item())));
            if(smelt!=null)return recipe(level,smelt.raw())?new SmeltingDemand(smelt,ingredient.count()):null;
        }
        return null;
    }
    static boolean processingRecipeAvailable(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(state==null||source==null||!level.getServer().isSameThread())return false;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{return MunicipalRepairProduction.recipeAvailable(level,state,source,product)
                ||source.municipalOreSupplier()&&buildingDemand(level,state,source,product)!=null;}
        finally{state.reconstructionCommit=previous;}
    }
    private static boolean sameBuildingWork(List<ItemStack> machine,BuildingSmelt recipe){
        return (machine.get(0).isEmpty()||MunicipalRepairSupply.matches(machine.get(0),recipe.raw()))
                &&(machine.get(2).isEmpty()||MunicipalRepairSupply.matches(machine.get(2),recipe.result()));
    }
    private static Task buildingTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                     List<ItemStack> stock,SmeltingDemand demand){
        var smelt=demand.recipe();int missing=demand.count()-count(stock,smelt.result());
        var f=furnace(level,source);var pos=MunicipalOreYard.furnace(source);
        if(missing<=0||f==null||!safeMachine(level,f)||!sameBuildingWork(inventory(f),smelt))return null;
        var output=f.getItem(2);var input=f.getItem(0);var fuel=f.getItem(1);
        if(!output.isEmpty())return insert(new ArrayList<>(stock),output)?new Task(Kind.FURNACE,pos,null,smelt.raw(),missing):null;
        boolean lit=level.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT);
        if(input.isEmpty()&&count(stock,smelt.raw())==0
                ||!lit&&fuel.isEmpty()&&count(stock,Items.COAL)==0
                ||new ItemStack(Items.COAL).getBurnTime(RecipeType.SMELTING)<=0)return null;
        return new Task(Kind.FURNACE,pos,null,smelt.raw(),missing);
    }
    /** A standing barrel target for one current batch. Already cooked output
     * and native machine input reduce raw purchases. Actual stored fuel or a
     * burning furnace postpones another one-coal purchase until it is needed. */
    static int smeltingInputDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product,String offered){
        if(state==null||source==null||!source.municipalOreSupplier()||!level.getServer().isSameThread())return 0;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            var demand=buildingDemand(level,state,source,product);
            var barrel=MunicipalRepairSupply.storage(level,state,source);var f=furnace(level,source);
            if(demand==null||barrel==null||f==null||!safeMachine(level,f))return 0;
            var stock=snapshot(barrel);var machine=inventory(f);var smelt=demand.recipe();
            if(!sameBuildingWork(machine,smelt)||count(stock,BuiltInRegistries.ITEM.get(ResourceLocation.parse(product)))>0)return 0;
            int remaining=Math.max(0,demand.count()-count(stock,smelt.result())-count(machine,smelt.result()));
            int target=0;
            if(BuiltInRegistries.ITEM.getKey(smelt.raw()).toString().equals(offered))
                target=Math.max(0,remaining-count(machine,smelt.raw()));
            else if("minecraft:coal".equals(offered)&&remaining>0&&machine.get(1).isEmpty()
                    &&!level.getBlockState(MunicipalOreYard.furnace(source)).getValue(AbstractFurnaceBlock.LIT)
                    &&new ItemStack(Items.COAL).getBurnTime(RecipeType.SMELTING)>0)target=1;
            return ownsMachine(level,state,source,barrel,f)&&unchanged(barrel,stock)&&sameInventory(f,machine)?target:0;
        }finally{state.reconstructionCommit=previous;}
    }
    static int developmentInputDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered){
        if(state==null||!level.getServer().isSameThread())return 0;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            var project=state.development();String product=MunicipalRepairProduction.developmentProduct(level,state,project,source);
            int target=Math.max(smeltingInputDemand(level,state,source,product,offered),
                    replacementToolDemand(level,state,source,product,offered));
            return product!=null&&product.equals(MunicipalRepairProduction.developmentProduct(level,state,project,source))?target:0;
        }finally{state.reconstructionCommit=previous;}
    }
    /** Read-only priority; actual output collection precedes feeding, and an
     * in-progress native furnace never acquires another item type. */
    static Task task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(state==null||source==null||!source.municipalOreSupplier()||!level.getServer().isSameThread())return null;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{return taskGuarded(level,state,source,product);}
        finally{state.reconstructionCommit=previous;}
    }
    private static Task taskGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        return taskGuarded(level,state,source,product,null);
    }
    /** Quote-only admission: projected stock is never written or used to
     * perform mining. A genuine newly offered tool must unlock the exact
     * existing finite mining task, rather than merely be absent. */
    static int replacementToolDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                     String product,String offered){
        if(state==null||source==null||product==null||!"minecraft:iron_pickaxe".equals(offered)
                ||!source.municipalOreSupplier()||!level.getServer().isSameThread())return 0;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            var barrel=MunicipalRepairSupply.storage(level,state,source);
            if(barrel==null)return 0;
            var before=snapshot(barrel);
            if(toolSlot(before)>=0||count(before,BuiltInRegistries.ITEM.get(ResourceLocation.parse(product)))>0
                    ||!processingRecipeAvailable(level,state,source,product)
                    ||MunicipalRepairProduction.available(level,state,source,product))return 0;
            var projected=new ArrayList<>(before);
            if(!insert(projected,new ItemStack(Items.IRON_PICKAXE)))return 0;
            var selected=taskGuarded(level,state,source,product,projected);
            return selected!=null&&selected.kind()==Kind.MINE
                    &&MunicipalRepairSupply.storage(level,state,source)==barrel&&unchanged(barrel,before)?1:0;
        }finally{state.reconstructionCommit=previous;}
    }
    private static Task taskGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                    String product,List<ItemStack> projectedStock){
        if(MunicipalWaterSupply.WATER.equals(product)){
            var intake=MunicipalWaterSupply.task(level,state,source,product);
            if(intake!=null)return new Task(Kind.WATER,intake,null,null,0);
            if(!MunicipalWaterSupply.needsBucket(level,state,source))return null;
            product=MunicipalWaterSupply.BUCKET;
        }
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        var stock=projectedStock==null?snapshot(barrel):projectedStock;
        var building=buildingDemand(level,state,source,product);
        if(building!=null)return buildingTask(level,state,source,stock,building);
        if(source.municipalOperatingSupplier()&&MunicipalRepairProduction.recipeAvailable(level,state,source,product)){
            var resource=operatingIngredient(level,state,source,product,stock,0);
            if(resource!=null)return mineTask(level,state,source,stock,resource);
        }
        var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
        if(spec==null)return null;
        Item required=BuiltInRegistries.ITEM.get(ResourceLocation.parse(spec.input));
        int missing=spec.inputCount-count(stock,required);
        if(missing<=0)return null;
        if(required==Items.REDSTONE)return mineTask(level,state,source,stock,Resource.REDSTONE);
        Resource resource=required==Items.IRON_INGOT?Resource.IRON:required==Items.COPPER_INGOT?Resource.COPPER:null;
        if(resource==null||!recipe(level,resource.drop))return null;
        var f=furnace(level,source);var pos=MunicipalOreYard.furnace(source);
        if(f==null||!safeMachine(level,f))return null;
        var output=f.getItem(2);var input=f.getItem(0);var fuel=f.getItem(1);
        boolean lit=level.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT);
        if(!output.isEmpty())return insert(new ArrayList<>(stock),output)?new Task(Kind.FURNACE,pos,null,resource.drop,missing):null;
        if(!input.isEmpty()){
            if(lit||!fuel.isEmpty()||count(stock,Items.COAL)>0)return new Task(Kind.FURNACE,pos,null,resource.drop,missing);
            return mineTask(level,state,source,stock,Resource.COAL);
        }
        if(count(stock,resource.drop)==0)return mineTask(level,state,source,stock,resource);
        if(!lit&&fuel.isEmpty()&&count(stock,Items.COAL)==0)return mineTask(level,state,source,stock,Resource.COAL);
        return new Task(Kind.FURNACE,pos,null,resource.drop,missing);
    }
    private static Resource operatingIngredient(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                                String product,List<ItemStack> stock,int depth){
        var spec=RepairProductionPlan.specification(product).orElse(null);
        if(spec==null||depth>3)return null;
        for(var ingredient:spec.ingredients()){
            var needed=BuiltInRegistries.ITEM.get(ResourceLocation.parse(ingredient.item()));
            if(count(stock,needed)>=ingredient.count())continue;
            if(needed==Items.OAK_LOG)return Resource.OAK;
            if(needed==Items.COBBLESTONE)return Resource.STONE;
            if(MunicipalRepairProduction.recipeAvailable(level,state,source,ingredient.item())){
                var nested=operatingIngredient(level,state,source,ingredient.item(),stock,depth+1);
                if(nested!=null)return nested;
            }
        }
        return null;
    }
    private static boolean assigned(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination d,
                                    InfrastructurePlan.Facility source,Civilian worker){
        if(d.job().work==RepairWork.WATER_REFILL)return MunicipalWaterSupply.requested(level,state,d,source,worker);
        var job=d.job();var company=state.business(source.id());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return MunicipalPowerService.bound(state,plan)&&plan.repairSupplierAt(source.site()).filter(source::equals).isPresent()
                &&source.municipalOreSupplier()&&state.repairs.get(job.id)==job&&!job.complete()&&job.repairCargo==null
                &&worker.id.equals(job.repairWorker)&&worker.job==Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&source.id().equals(worker.location)&&source.id().equals(worker.workplace)
                &&company!=null&&company.employees.contains(worker.id)&&CityRepairCrew.incidentFree(state,worker)
                &&level.hasChunkAt(d.position())&&level.getBlockState(d.position()).isAir()&&level.getBlockEntity(d.position())==null;
    }
    private static List<ItemStack> inventory(Container container){
        var result=new ArrayList<ItemStack>();
        for(int i=0;i<container.getContainerSize();i++)result.add(container.getItem(i).copy());
        return result;
    }
    private static boolean sameInventory(Container container,List<ItemStack> expected){
        if(container.getContainerSize()!=expected.size())return false;
        for(int i=0;i<expected.size();i++)if(!ItemStack.matches(container.getItem(i),expected.get(i)))return false;
        return true;
    }
    private static boolean ownsMachine(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                       BarrelBlockEntity barrel,FurnaceBlockEntity machine){
        return MunicipalRepairSupply.storage(level,state,source)==barrel&&furnace(level,source)==machine;
    }
    /** Pure checks on the post-authorization snapshot. Native recipe callbacks
     * may have replaced a machine stack after its earlier safeMachine read.
     * The original metal path keeps its two supported metals; building work
     * may touch only its exact selected input and plain cooked output. */
    private static boolean machineContents(Task task,List<ItemStack> contents){
        if(contents.size()!=3||task.raw()==null)return false;
        var input=contents.get(0);var fuel=contents.get(1);var output=contents.get(2);
        if(!fuel.isEmpty()&&!MunicipalRepairSupply.matches(fuel,Items.COAL))return false;
        var building=buildingSmelt(smelted(task.raw()));
        if(building!=null)return sameBuildingWork(contents,building);
        return (input.isEmpty()||(input.is(Items.RAW_IRON)||input.is(Items.RAW_COPPER))&&MunicipalRepairSupply.matches(input,input.getItem()))
                &&(output.isEmpty()||(output.is(Items.IRON_INGOT)||output.is(Items.COPPER_INGOT))&&MunicipalRepairSupply.matches(output,output.getItem()));
    }
    /** Only an exact reserved source plus an entirely unchanged destination
     * can be refunded. A completed or foreign write never recreates its input. */
    private static void refundMachineTransfer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                               BarrelBlockEntity barrel,FurnaceBlockEntity machine,Container from,int slot,
                                               ItemStack original,List<ItemStack> reservedStock,List<ItemStack> reservedMachine){
        if(ownsMachine(level,state,source,barrel,machine)&&unchanged(barrel,reservedStock)
                &&sameInventory(machine,reservedMachine))from.setItem(slot,original.copy());
    }
    /** One native slot changes custody at a time. Reserve its actual source
     * before publishing the destination, including callbacks from furnace
     * recipe lookup and container notifications. No timer or recipe executes
     * here; the ordinary furnace remains the sole smelting owner. */
    private static boolean machineTransfer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                            BarrelBlockEntity barrel,FurnaceBlockEntity machine,Task task,
                                            boolean intoMachine,int fromSlot,int toSlot,int maximum,BooleanSupplier authorized){
        if(!state.reconstructionCommit||!authorized.getAsBoolean()||!ownsMachine(level,state,source,barrel,machine))return false;
        var stockBefore=snapshot(barrel);var machineBefore=inventory(machine);
        if(!machineContents(task,machineBefore))return false;
        Container from=intoMachine?barrel:machine,to=intoMachine?machine:barrel;
        var fromBefore=(intoMachine?stockBefore:machineBefore).get(fromSlot);
        var toBefore=(intoMachine?machineBefore:stockBefore).get(toSlot);
        if(fromBefore.isEmpty()||fromBefore.getCount()>fromBefore.getMaxStackSize()
                ||intoMachine&&!MunicipalRepairSupply.matches(fromBefore,toSlot==1?Items.COAL:task.raw())
                ||!toBefore.isEmpty()&&!ItemStack.isSameItemSameComponents(fromBefore,toBefore))return false;
        int amount=Math.min(Math.min(maximum,fromBefore.getCount()),
                Math.min(to.getMaxStackSize(fromBefore),fromBefore.getMaxStackSize())-toBefore.getCount());
        if(amount<=0)return false;
        var remaining=fromBefore.getCount()==amount?ItemStack.EMPTY:fromBefore.copyWithCount(fromBefore.getCount()-amount);
        var received=fromBefore.copyWithCount(toBefore.getCount()+amount);
        var stockReserved=new ArrayList<>(stockBefore);var machineReserved=new ArrayList<>(machineBefore);
        (intoMachine?stockReserved:machineReserved).set(fromSlot,remaining);
        var stockAfter=new ArrayList<>(stockReserved);var machineAfter=new ArrayList<>(machineReserved);
        (intoMachine?machineAfter:stockAfter).set(toSlot,received);
        Throwable pending=null;boolean reservationAttempted=false;
        try{
            // Native recipe authorization may call external code. Check its
            // answer before the complete custody snapshot, never after it.
            if(!authorized.getAsBoolean()||!machineContents(task,machineBefore)||!ownsMachine(level,state,source,barrel,machine)
                    ||!unchanged(barrel,stockBefore)||!sameInventory(machine,machineBefore))return false;
            reservationAttempted=true;
            from.setItem(fromSlot,remaining.copy());
            if(!authorized.getAsBoolean()){
                refundMachineTransfer(level,state,source,barrel,machine,from,fromSlot,fromBefore,stockReserved,machineReserved);
                return false;
            }
            if(!machineContents(task,machineReserved)||!ownsMachine(level,state,source,barrel,machine)||!unchanged(barrel,stockReserved)
                    ||!sameInventory(machine,machineReserved))return false;
            to.setItem(toSlot,received.copy());
            if(ownsMachine(level,state,source,barrel,machine)&&unchanged(barrel,stockAfter)
                    &&sameInventory(machine,machineAfter))return true;
            refundMachineTransfer(level,state,source,barrel,machine,from,fromSlot,fromBefore,stockReserved,machineReserved);
            return false;
        }catch(RuntimeException|Error failure){
            pending=failure;
            try{if(reservationAttempted)refundMachineTransfer(level,state,source,barrel,machine,from,fromSlot,fromBefore,stockReserved,machineReserved);}
            catch(RuntimeException|Error rollback){failure.addSuppressed(rollback);}
            throw failure;
        }finally{
            // Furnace output/fuel setters do not mark their owner dirty.
            // Preserve both native owners even when a notification threw.
            try{
                try{barrel.setChanged();}
                catch(RuntimeException|Error dirty){if(pending!=null)pending.addSuppressed(dirty);else{pending=dirty;throw dirty;}}
            }finally{
                try{machine.setChanged();}
                catch(RuntimeException|Error dirty){if(pending!=null)pending.addSuppressed(dirty);else throw dirty;}
            }
        }
    }
    private static int firstSlot(List<ItemStack> stock,Item item){
        for(int i=0;i<stock.size();i++)if(MunicipalRepairSupply.matches(stock.get(i),item))return i;
        return -1;
    }
    private static int receiveSlot(List<ItemStack> stock,ItemStack output){
        for(int i=0;i<stock.size();i++){
            var current=stock.get(i);
            if(ItemStack.isSameItemSameComponents(current,output)&&current.getCount()<current.getMaxStackSize())return i;
        }
        for(int i=0;i<stock.size();i++)if(stock.get(i).isEmpty())return i;
        return -1;
    }
    /** Native furnace owns burn time, recipe execution and stored output.
     * The same reconstruction guard covers all callback-capable reads and
     * both directions of the existing native inventory transfer. */
    private static boolean furnaceWork(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task){
        return furnaceWork(level,state,source,task,()->true);
    }
    private static boolean furnaceWork(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task,
                                        BooleanSupplier authorized){
        if(state.reconstructionCommit||!level.getServer().isSameThread())return false;
        state.reconstructionCommit=true;
        try{return furnaceWorkGuarded(level,state,source,task,authorized);}
        finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }
    private static boolean furnaceWorkGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task,
                                               BooleanSupplier authorized){
        var barrel=MunicipalRepairSupply.storage(level,state,source);var f=furnace(level,source);
        if(barrel==null||f==null||!safeMachine(level,f)||!authorized.getAsBoolean())return false;
        var before=snapshot(barrel);var machine=inventory(f);
        if(!machineContents(task,machine))return false;
        var input=machine.get(0);var fuel=machine.get(1);var output=machine.get(2);
        if(!output.isEmpty()){
            // Keep the original full-output capacity admission. Each partial
            // stack takes custody separately, leaving any uncollected result
            // in the actual furnace if a callback interrupts this operation.
            if(!insert(new ArrayList<>(before),output))return false;
            for(int n=0;n<barrel.getContainerSize()&&!f.getItem(2).isEmpty();n++){
                var remaining=f.getItem(2).copy();
                if(!ItemStack.isSameItemSameComponents(remaining,output))return false;
                int slot=receiveSlot(snapshot(barrel),remaining);
                if(slot<0||!machineTransfer(level,state,source,barrel,f,task,false,2,slot,remaining.getCount(),authorized))return false;
            }
            if(!f.getItem(2).isEmpty())return false;
        }else{
            boolean lit=level.getBlockState(task.position()).getValue(AbstractFurnaceBlock.LIT);
            boolean addFuel=!lit&&fuel.isEmpty();
            int load=input.isEmpty()?Math.min(Math.min(8,task.need()),count(before,task.raw())):0;
            if(load==0&&input.isEmpty()||load>0&&!recipe(level,task.raw()))return false;
            if(!addFuel&&load==0)return false; // Native cooking is already underway.
            int fuelSlot=firstSlot(before,Items.COAL),rawSlot=firstSlot(before,task.raw());
            if(addFuel&&fuelSlot<0||load>0&&rawSlot<0)return false;
            int remaining=load;
            for(int slot=0;slot<before.size()&&remaining>0;slot++)if(MunicipalRepairSupply.matches(before.get(slot),task.raw())){
                int amount=Math.min(remaining,before.get(slot).getCount());
                if(!machineTransfer(level,state,source,barrel,f,task,true,slot,0,amount,authorized))return false;
                remaining-=amount;
            }
            if(remaining>0)return false;
            if(addFuel&&!machineTransfer(level,state,source,barrel,f,task,true,fuelSlot,1,1,authorized))return false;
        }
        barrel.setChanged();f.setChanged();return true;
    }
    /** Actual native loot, exact tool wear, bounded original cell receipt. A
     * plain borrowed stock tool loses one durability; no artificial item grant. */
    private static boolean extract(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task,Villager body){
        return extract(level,state,source,task,body,()->true);
    }
    private static boolean extract(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task,Villager body,
                                    BooleanSupplier authorized){
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||task.kind()!=Kind.MINE||task.cell()==null)return false;
        var cell=task.cell();var resource=cell.resource();var pos=cell.position();var original=MunicipalOreYard.cell(source,pos);
        if(original==null||!original.equals(cell)||!canExtract(source,oreMask(state,source),cell.index())
                ||!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)||TrainingService.blocksAt(level,pos)
                ||level.getBlockEntity(pos)!=null||!CityRepairCrew.present(level,body,source,pos))return false;
        var block=level.getBlockState(pos);var before=snapshot(barrel);int index=toolSlot(before);
        if(index<0||!block.is(resource.block)||block.requiresCorrectToolForDrops()&&!before.get(index).isCorrectToolForDrops(block)||!canReceiveLoot(before,resource))return false;
        var tool=before.get(index).copy();
        var drops=Block.getDrops(block,level,pos,null,body,tool);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),resource.drop)
                ||drops.getFirst().getCount()>drops.getFirst().getMaxStackSize())return false;
        var after=new ArrayList<>(before);
        int wear=tool.getDamageValue()+1;
        if(wear>=tool.getMaxDamage())after.set(index,ItemStack.EMPTY);
        else{tool.setDamageValue(wear);after.set(index,tool);}
        if(!insert(after,drops.getFirst())||!authorized.getAsBoolean()
                ||MunicipalRepairSupply.storage(level,state,source)!=barrel||!unchanged(barrel,before)
                ||!block.equals(level.getBlockState(pos))||level.getBlockEntity(pos)!=null
                ||!canExtract(source,oreMask(state,source),cell.index()))return false;
        if(!level.setBlock(pos,Blocks.AIR.defaultBlockState(),3))return false;
        if(!(source.municipalOperatingSupplier()?state.recordOperatingMunicipalOre(source.id(),cell.index()):state.recordMunicipalOre(source.id(),cell.index())))throw new IllegalStateException("Municipal ore receipt changed on server thread");
        SocietyServices.changed(level.getServer());
        // A normal native neighbor callback may have moved the borrowed tool
        // or replaced either owner. The consumed original cell stays spent;
        // changed custody cannot authorize publication from a stale snapshot.
        if(!authorized.getAsBoolean()||!level.getBlockState(pos).isAir()||level.getBlockEntity(pos)!=null
                ||MunicipalRepairSupply.storage(level,state,source)!=barrel||!unchanged(barrel,before))return false;
        commit(barrel,before,after);return true;
    }
    static boolean work(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination d,
                        InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||d==null||source==null||worker==null
                ||state.civilian(worker.id)!=worker||!assigned(level,state,d,source,worker))return false;
        var task=task(level,state,source,d.item());
        var body=CityLifeService.transitBody(level,worker.id);
        if(task==null||!CityRepairCrew.present(level,body,source,task.position()))return false;
        if(task.kind()==Kind.WATER)return MunicipalWaterSupply.collect(level,state,d,source,worker);
        if(task.kind()==Kind.FURNACE){
            // Canonical water retains its original request/collection owner.
            if(d.job().work==RepairWork.WATER_REFILL)return furnaceWork(level,state,source,task);
            return furnaceWork(level,state,source,task,()->recipe(level,task.raw())
                    &&processingRecipeAvailable(level,state,source,d.item())
                    &&assigned(level,state,d,source,worker)&&state.civilian(worker.id)==worker
                    &&d.equals(CityRepairProcurement.destination(level,state,d.job()))
                    &&source.site().equals(d.facility().site())&&CityRepairProcurement.needsWork(level,d)
                    &&!CityRepairProcurement.alreadySupplied(level,state,d)
                    &&CityRepairProcurement.canReceive(level,state,d)
                    &&MunicipalRepairSelection.ready(level,d.facility(),d.job())
                    &&CityRepairProcurement.payable(state,d.facility(),state.business(source.id()),d.item())
                    &&CityRepairProcurement.carriedJob(state,worker)==null
                    &&CityRepairCrew.present(level,body,source,task.position()));
        }
        return mineWork(level,state,d.job(),source,worker,task,body,()->true);
    }
    private static boolean mineWork(ServerLevel level,CityLifeState state,Object demand,InfrastructurePlan.Facility source,
                                    Civilian worker,Task task,Villager body,BooleanSupplier authorized){
        if(body.isOnFire()||body.isInWater()||body.isPassenger())return false;
        var stock=MunicipalRepairSupply.storage(level,state,source);if(stock==null)return false;
        var snapshot=snapshot(stock);int slot=toolSlot(snapshot);if(slot<0)return false;
        var tool=snapshot.get(slot);long now=level.getGameTime();
        var sources=WORK.computeIfAbsent(level,ignored->new java.util.HashMap<>());var old=sources.get(source.id());
        if(old!=null&&!old.worker().equals(worker.id)&&now>=old.progress().last()&&now-old.progress().last()<=MunicipalOrePolicy.MAX_GAP)return false;
        var progress=MunicipalOrePolicy.observe(old!=null&&old.demand()==demand&&old.worker().equals(worker.id)
                &&old.cell()==task.cell().index()&&ItemStack.matches(old.tool(),tool)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){sources.put(source.id(),new Mining(demand,worker.id,task.cell().index(),tool.copy(),progress));return false;}
        sources.remove(source.id());return extract(level,state,source,task,body,authorized);
    }
    private static boolean developmentAssigned(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                                InfrastructurePlan.Facility source,Civilian worker,String product){
        return project!=null&&source!=null&&worker!=null&&product!=null&&state.civilian(worker.id)==worker
                &&source.municipalOreSupplier()&&worker.id.equals(project.worker)
                &&CityDevelopment.eligible(state,worker,state.business(source.id()))
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&worker.location.equals(source.id())&&worker.workplace.equals(source.id())
                &&product.equals(MunicipalRepairProduction.developmentProduct(level,state,project,source));
    }
    /** Exact finite operating inputs use the same native stockpile and
     * observed work owner as repairs. No resource is added by demand. */
    static Task plantTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(state==null||source==null||item==null||!level.getServer().isSameThread()||!source.municipalOreSupplier())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||plan.repairSupplierAt(source.site()).filter(source::equals).isEmpty())return null;
        Resource resource=switch(item){
            case "minecraft:coal"->Resource.COAL;
            case "minecraft:raw_iron"->Resource.IRON;
            case "minecraft:raw_copper"->Resource.COPPER;
            case "minecraft:oak_log"->source.municipalOperatingSupplier()?Resource.OAK:null;
            case "minecraft:cobblestone"->source.municipalOperatingSupplier()?Resource.STONE:null;
            default->null;
        };
        if(resource==null)return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null)return null;
        var stock=snapshot(barrel);
        return count(stock,resource.drop)>0?null:mineTask(level,state,source,stock,resource);
    }
    static int plantToolDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered){
        if(!"minecraft:iron_pickaxe".equals(offered)||source==null||!source.municipalOreSupplier())return 0;
        var stock=MunicipalRepairSupply.storage(level,state,source);if(stock==null)return 0;
        var before=snapshot(stock);if(toolSlot(before)>=0)return 0;
        var projected=new ArrayList<>(before);if(!insert(projected,new ItemStack(Items.IRON_PICKAXE)))return 0;
        for(var resource:Resource.values()){
            if((resource==Resource.OAK||resource==Resource.STONE)&&!source.municipalOperatingSupplier())continue;
            String item=BuiltInRegistries.ITEM.getKey(resource.drop).toString();
            if(MunicipalPlantOperations.requestedSupply(level,state,source,item)>count(before,resource.drop)
                    &&mineTask(level,state,source,projected,resource)!=null
                    &&MunicipalRepairSupply.storage(level,state,source)==stock&&unchanged(stock,before))return 1;
        }
        return 0;
    }
    static boolean plantWork(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                              Civilian worker,String item,Object demand,BooleanSupplier authorized){
        if(state==null||state.reconstructionCommit||worker==null||demand==null||!level.getServer().isSameThread())return false;
        state.reconstructionCommit=true;
        try{
            var task=plantTask(level,state,source,item);var body=CityLifeService.transitBody(level,worker.id);
            if(task==null||state.civilian(worker.id)!=worker||!authorized.getAsBoolean()
                    ||!CityRepairCrew.present(level,body,source,task.position()))return false;
            BooleanSupplier current=()->authorized.getAsBoolean()&&state.civilian(worker.id)==worker
                    &&MunicipalRepairSupply.storage(level,state,source)!=null
                    &&CityRepairCrew.present(level,body,source,task.position());
            return mineWork(level,state,demand,source,worker,task,body,current);
        }finally{state.reconstructionCommit=false;}
    }
    /** Select from original finite sources or actual supplied smelting inputs
     * only after finished stock and a ready native bench batch have priority.
     * No ore placement or unavailable material is inferred from demand. */
    static Task developmentTask(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                 InfrastructurePlan.Facility source,Civilian worker,String product){
        if(state==null||!level.getServer().isSameThread())return null;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{
            if(!developmentAssigned(level,state,project,source,worker,product)
                    ||!processingRecipeAvailable(level,state,source,product))return null;
            var barrel=MunicipalRepairSupply.storage(level,state,source);
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(product));
            if(barrel==null||CityRepairProcurement.slot(barrel,item)>=0
                    ||MunicipalRepairProduction.available(level,state,source,product))return null;
            var selected=task(level,state,source,product);
            return selected!=null&&selected.kind()!=Kind.WATER&&developmentAssigned(level,state,project,source,worker,product)?selected:null;
        }finally{state.reconstructionCommit=previous;}
    }
    /** The existing project and engineer authorize the same physical ore and
     * furnace operations used by repairs. Processing grants no construction,
     * cargo, fee or wage; ordinary bench work and pickup follow later. */
    static boolean developmentWork(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                    InfrastructurePlan.Facility source,Civilian worker,String product){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread())return false;
        state.reconstructionCommit=true;
        try{
            var selected=developmentTask(level,state,project,source,worker,product);
            var body=worker==null?null:CityLifeService.transitBody(level,worker.id);
            if(selected==null||!CityRepairCrew.present(level,body,source,selected.position())
                    ||body.isOnFire()||body.isInWater()||body.isPassenger())return false;
            BooleanSupplier authorized=()->(selected.kind()!=Kind.FURNACE||recipe(level,selected.raw()))
                    &&processingRecipeAvailable(level,state,source,product)
                    &&developmentAssigned(level,state,project,source,worker,product)
                    &&CityRepairCrew.present(level,body,source,selected.position());
            if(!authorized.getAsBoolean())return false;
            return selected.kind()==Kind.FURNACE?furnaceWorkGuarded(level,state,source,selected,authorized)
                    :mineWork(level,state,project,source,worker,selected,body,authorized);
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }
    static void stopped(ServerLevel level){WORK.remove(level);}
}
