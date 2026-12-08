package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.city.infrastructure.MunicipalOreYard.Resource;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
    enum Kind { MINE, FURNACE }
    record Task(Kind kind,BlockPos position,MunicipalOreYard.Cell cell,Item raw,int need){}
    private record Mining(CityLifeState state,Object demand,UUID worker,int cell,ItemStack tool,MunicipalOrePolicy.Work progress){}
    /** Transient attendance belongs to this exact saved project and work cell.
     * It never creates a second job, stock receipt, timer or material owner. */
    private record DevelopmentDemand(DevelopmentProject project,int cursor,int repairIndex){}
    private record ReservoirDemand(UUID job,int cursor){}
    private static final WeakHashMap<ServerLevel,LinkedHashMap<String,Mining>> WORK=new WeakHashMap<>();
    private MunicipalRawSupply(){}

    static List<ItemStack> snapshot(BarrelBlockEntity b){
        var result=new ArrayList<ItemStack>();
        for(int i=0;i<b.getContainerSize();i++)result.add(b.getItem(i).copy());
        return result;
    }
    static int count(List<ItemStack> stock,Item item){
        return stock.stream().filter(s->MunicipalRepairSupply.matches(s,item)).mapToInt(ItemStack::getCount).sum();
    }
    /** Remove exact ordinary items from a private inventory snapshot only.
     * The caller owns any subsequent live inventory transaction. */
    static boolean remove(List<ItemStack> stock,Item item,int amount){
        if(amount<0||count(stock,item)<amount)return false;
        for(int i=0;i<stock.size()&&amount>0;i++){
            var s=stock.get(i);if(!MunicipalRepairSupply.matches(s,item))continue;
            int n=Math.min(amount,s.getCount());amount-=n;
            stock.set(i,n==s.getCount()?ItemStack.EMPTY:s.copyWithCount(s.getCount()-n));
        }
        return true;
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
    static boolean ordinaryPickaxe(ItemStack tool){
        if(!tool.is(Items.IRON_PICKAXE)||tool.getCount()!=1||tool.getDamageValue()<0||tool.getDamageValue()>=tool.getMaxDamage())return false;
        var expected=new ItemStack(Items.IRON_PICKAXE);expected.setDamageValue(tool.getDamageValue());
        return ItemStack.matches(tool,expected);
    }
    static int toolSlot(List<ItemStack> stock){
        for(int i=0;i<stock.size();i++)if(ordinaryPickaxe(stock.get(i)))return i;
        return -1;
    }
    private static boolean canReceiveLoot(List<ItemStack> stock,Resource resource){
        return insert(new ArrayList<>(stock),new ItemStack(resource.drop,new ItemStack(resource.drop).getMaxStackSize()));
    }
    private static Task mineTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                 List<ItemStack> stock,Resource resource){
        int tool=toolSlot(stock);
        long mask=state.municipalOreMask(source.id());
        if(tool<0||!MunicipalOrePolicy.validMask(mask)||!canReceiveLoot(stock,resource)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return null;
        for(var cell:MunicipalOreYard.cells(source)){
            var pos=cell.position();
            if(cell.resource()!=resource||!MunicipalOrePolicy.canExtract(mask,cell.index())||!level.hasChunkAt(pos)
                    ||!level.getWorldBorder().isWithinBounds(pos)
                    ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)
                    ||TrainingService.blocksAt(level,pos)||level.getBlockEntity(pos)!=null)continue;
            var block=level.getBlockState(pos);
            if(block.is(resource.block)&&stock.get(tool).isCorrectToolForDrops(block))
                return new Task(Kind.MINE,pos,cell,null,0);
        }
        return null;
    }
    private static FurnaceBlockEntity furnace(ServerLevel level,InfrastructurePlan.Facility source){
        var pos=MunicipalOreYard.furnace(source);
        if(!source.municipalOreSupplier()||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.FURNACE))return null;
        return level.getBlockEntity(pos) instanceof FurnaceBlockEntity f&&!f.isRemoved()?f:null;
    }
    private static Item ingot(Item raw){return raw==Items.RAW_IRON?Items.IRON_INGOT:raw==Items.RAW_COPPER?Items.COPPER_INGOT:Items.AIR;}
    private static boolean recipe(ServerLevel level,Item raw){return recipeTicks(level,raw)>0;}
    /** Shared exact native smelting recipe admission. No cook time is set
     * by this helper; the original furnace alone advances its own process. */
    static int recipeTicks(ServerLevel level,Item raw){
        Item result=ingot(raw);
        if(result==Items.AIR)return 0;
        var input=new SingleRecipeInput(new ItemStack(raw));
        var holder=level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,input,level).orElse(null);
        if(holder==null)return 0;
        var r=holder.value();var output=r.assemble(input,level.registryAccess());
        return r.matches(input,level)&&ItemStack.matches(output,new ItemStack(result))
                &&r.getCookingTime()>0&&r.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)?r.getCookingTime():0;
    }
    private static boolean safeMachine(ServerLevel level,FurnaceBlockEntity f){
        var input=f.getItem(0);var fuel=f.getItem(1);var output=f.getItem(2);
        return (input.isEmpty()||ingot(input.getItem())!=Items.AIR&&MunicipalRepairSupply.matches(input,input.getItem())&&recipe(level,input.getItem()))
                &&(fuel.isEmpty()||MunicipalRepairSupply.matches(fuel,Items.COAL))
                &&(output.isEmpty()||(output.is(Items.IRON_INGOT)||output.is(Items.COPPER_INGOT))&&MunicipalRepairSupply.matches(output,output.getItem()));
    }
    /** Read-only priority; actual output collection precedes feeding, and an
     * in-progress native furnace never acquires another item type. */
    static Task task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String product){
        if(!source.municipalOreSupplier()||!level.getServer().isSameThread())return null;
        if("minecraft:water_bucket".equals(product)){
            if(!MunicipalWaterSupply.bucketNeeded(level,state,source))return null;
            product="minecraft:bucket";
        }
        var spec=RepairProductionPlan.Recipe.find(product).orElse(null);
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(spec==null||barrel==null)return null;
        var stock=snapshot(barrel);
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
    private static boolean assigned(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination d,
                                    InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||d==null||source==null||worker==null)return false;
        var job=d.job();var company=state.business(source.id());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return MunicipalPowerService.bound(state,plan)&&plan.repairSupplier(source.site()).filter(source::equals).isPresent()
                &&source.site().equals(d.facility().site())&&source.municipalOreSupplier()&&state.repairs.get(job.id)==job&&!job.complete()&&job.repairCargo==null
                &&worker.id.equals(job.repairWorker)&&worker.job==Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&worker.trip==null&&worker.destination.isEmpty()&&worker.routine==Routine.WORKING
                &&source.id().equals(worker.location)&&source.id().equals(worker.workplace)
                &&company!=null&&company.employees.contains(worker.id)&&CityRepairCrew.incidentFree(state,worker)
                &&level.hasChunkAt(d.position())&&level.getBlockEntity(d.position())==null
                &&(job.work==RepairWork.WATER_REFILL
                    ?d.equals(CityRepairProcurement.destination(level,state,job))
                        &&CityRepairProcurement.needsWork(level,d)&&!CityRepairProcurement.alreadySupplied(level,state,d)
                        &&MunicipalRepairSelection.ready(level,d.facility(),job)
                        &&MunicipalRepairSupply.storage(level,state,d.facility())!=null
                        &&CityRepairProcurement.payable(state,d.facility(),company,d.item())
                        &&CityRepairProcurement.carriedJob(state,worker)==null
                        &&MunicipalWaterSupply.bucketNeeded(level,state,source)
                    :level.getBlockState(d.position()).isAir());
    }
    /** The current funded project may ask the existing finite supplier for
     * its immediate recipe input. Finished stock and a ready native recipe
     * take precedence; no future work or recursive recipe is manufactured. */
    static Task developmentTask(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||source==null||worker==null||project==null
                ||!level.getServer().isSameThread()||!source.municipalOreSupplier()
                ||!source.id().equals(project.supplier)||!worker.id.equals(project.worker)
                ||state.civilian(worker.id)!=worker||worker.job!=Job.ENGINEER||worker.health<16||worker.recoveryUntil>=0
                ||worker.trip!=null||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING
                ||!source.id().equals(worker.location)||!source.id().equals(worker.workplace)
                ||!CityRepairCrew.incidentFree(state,worker)||CityRepairProcurement.carriedJob(state,worker)!=null
                ||state.repairs.values().stream().anyMatch(job->worker.id.equals(job.repairWorker))
                ||state.developments().stream().anyMatch(other->other!=project&&worker.id.equals(other.worker)))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);var company=state.business(source.id());
        if(!MunicipalPowerService.bound(state,plan)||plan.repairSupplier(source.site()).filter(source::equals).isEmpty()
                ||company==null||company.job!=Job.ENGINEER||!company.employees.contains(worker.id)
                ||company.cash>=CityLifeState.MAX_MONEY
                ||project.repairIndex>=0&&state.publicBalance(source.countryId())<1)return null;
        String product=MunicipalRepairProduction.developmentProduct(level,state,project);
        if(product==null)return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(product));
        if(barrel==null||count(snapshot(barrel),item)>0||MunicipalRepairProduction.available(level,state,source,product))return null;
        return task(level,state,source,product);
    }
    /** Same original worker, native loot/tool, finite-cell receipt and furnace
     * as repairs. Mining attendance resets when the requested work changes. */
    static boolean workDevelopment(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                   InfrastructurePlan.Facility source,Civilian worker){
        var task=developmentTask(level,state,project,source,worker);
        return task!=null&&work(level,state,source,worker,
                new DevelopmentDemand(project,project.cursor,project.repairIndex),task);
    }
    /** Native furnace owns burn time, recipe execution and stored output.
     * Do not set cook progress, spawn an ingot or claim absent output. */
    private static boolean furnaceWork(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task){
        var barrel=MunicipalRepairSupply.storage(level,state,source);var f=furnace(level,source);
        if(barrel==null||f==null||!safeMachine(level,f))return false;
        var before=snapshot(barrel);var after=new ArrayList<>(before);
        var input=f.getItem(0).copy();var fuel=f.getItem(1).copy();var output=f.getItem(2).copy();
        if(!output.isEmpty()){
            if(!insert(after,output)||!unchanged(barrel,before)||!ItemStack.matches(f.getItem(2),output))return false;
            commit(barrel,before,after);f.setItem(2,ItemStack.EMPTY);f.setChanged();
        }else{
            boolean lit=level.getBlockState(task.position()).getValue(AbstractFurnaceBlock.LIT);
            boolean addFuel=!lit&&fuel.isEmpty();
            int load=input.isEmpty()?Math.min(Math.min(8,task.need()),count(before,task.raw())):0;
            if(load==0&&input.isEmpty()||load>0&&!recipe(level,task.raw()))return false;
            if(!addFuel&&load==0)return false; // Native cooking is already underway.
            if(addFuel&&!remove(after,Items.COAL,1))return false;
            if(load>0&&!remove(after,task.raw(),load))return false;
            if(!unchanged(barrel,before)||!ItemStack.matches(f.getItem(0),input)||!ItemStack.matches(f.getItem(1),fuel))return false;
            commit(barrel,before,after);
            if(load>0)f.setItem(0,new ItemStack(task.raw(),load));
            if(addFuel)f.setItem(1,new ItemStack(Items.COAL));
            f.setChanged();
        }
        state.changed();SocietyServices.changed(level.getServer());return true;
    }
    /** Actual native loot, exact tool wear, bounded original cell receipt. A
     * plain borrowed stock tool loses one durability; no artificial item grant. */
    private static boolean extract(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Task task,Villager body){
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||task.kind()!=Kind.MINE||task.cell()==null)return false;
        var cell=task.cell();var resource=cell.resource();var pos=cell.position();var original=MunicipalOreYard.cell(source,pos);
        if(original==null||!original.equals(cell)||!MunicipalOrePolicy.canExtract(state.municipalOreMask(source.id()),cell.index())
                ||!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)||TrainingService.blocksAt(level,pos)
                ||level.getBlockEntity(pos)!=null||!CityRepairCrew.present(level,body,source,pos))return false;
        var block=level.getBlockState(pos);var before=snapshot(barrel);int index=toolSlot(before);
        if(index<0||!block.is(resource.block)||!before.get(index).isCorrectToolForDrops(block)||!canReceiveLoot(before,resource))return false;
        var tool=before.get(index).copy();
        var drops=Block.getDrops(block,level,pos,null,body,tool);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),resource.drop)
                ||drops.getFirst().getCount()>drops.getFirst().getMaxStackSize())return false;
        var after=new ArrayList<>(before);
        int wear=tool.getDamageValue()+1;
        if(wear>=tool.getMaxDamage())after.set(index,ItemStack.EMPTY);
        else{tool.setDamageValue(wear);after.set(index,tool);}
        if(!insert(after,drops.getFirst())||!unchanged(barrel,before)||!block.equals(level.getBlockState(pos)))return false;
        if(!level.setBlock(pos,Blocks.AIR.defaultBlockState(),3))return false;
        if(!state.recordMunicipalOre(source.id(),cell.index()))throw new IllegalStateException("Municipal ore receipt changed on server thread");
        commit(barrel,before,after);SocietyServices.changed(level.getServer());return true;
    }
    static boolean work(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination d,
                        InfrastructurePlan.Facility source,Civilian worker){
        if(!assigned(level,state,d,source,worker))return false;
        return work(level,state,source,worker,d.job().id,task(level,state,source,d.item()));
    }
    /** Invoked only by the original local reservoir production duty after
     * its exact current record, stock, worker and native attendance checks. */
    static boolean workWorkshopReservoir(ServerLevel level,CityLifeState state,RepairJob job,
                                         InfrastructurePlan.Facility source,Civilian worker,Task task){
        if(state.reconstructionCommit||job==null||source==null||worker==null||task==null
                ||!level.getServer().isSameThread()||state.repairs.get(job.id)!=job||job.complete()||job.writing
                ||job.repairCargo!=null||!worker.id.equals(job.repairWorker)
                ||!source.municipalWorkshopAssetRepair()||!source.id().equals(job.facility))return false;
        return work(level,state,source,worker,new ReservoirDemand(job.id,job.cursor),task);
    }
    private static boolean work(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                Civilian worker,Object demand,Task task){
        var body=CityLifeService.transitBody(level,worker.id);
        if(task==null||!CityRepairCrew.present(level,body,source,task.position()))return false;
        if(task.kind()==Kind.FURNACE){
            state.reconstructionCommit=true;
            try{return furnaceWork(level,state,source,task);}
            finally{state.reconstructionCommit=false;}
        }
        if(body.isOnFire()||body.isInWater()||body.isPassenger())return false;
        var stock=MunicipalRepairSupply.storage(level,state,source);if(stock==null)return false;
        var snapshot=snapshot(stock);int slot=toolSlot(snapshot);if(slot<0)return false;
        var tool=snapshot.get(slot);long now=level.getGameTime();
        var attendance=WORK.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(!attendance.containsKey(source.id())&&attendance.size()>=InfrastructurePlan.MAX_MUNICIPAL_SITES){
            attendance.entrySet().removeIf(e->e.getValue().state()!=state||now<e.getValue().progress().last()
                    ||now-e.getValue().progress().last()>MunicipalOrePolicy.MAX_GAP);
            if(attendance.size()>=InfrastructurePlan.MAX_MUNICIPAL_SITES)return false;
        }
        var old=attendance.get(source.id());
        if(old!=null&&old.state()==state&&!old.worker().equals(worker.id)&&now>=old.progress().last()
                &&now-old.progress().last()<=MunicipalOrePolicy.MAX_GAP)return false;
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state()==state&&old.demand().equals(demand)&&old.worker().equals(worker.id)
                &&old.cell()==task.cell().index()&&ItemStack.matches(old.tool(),tool)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){attendance.put(source.id(),new Mining(state,demand,worker.id,task.cell().index(),tool.copy(),progress));return false;}
        attendance.remove(source.id());state.reconstructionCommit=true;
        try{return extract(level,state,source,task,body);}
        finally{state.reconstructionCommit=false;}
    }
    static void stopped(ServerLevel level){WORK.remove(level);}
}
