package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalTimberYard;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Reactive timber acquisition for the existing original storage-recovery job.
 * Native grown blocks, loot, seed custody and real attendance own the resource.
 * There is no timer that produces logs or forces a sapling to grow. */
final class MunicipalTimberSupply {
    enum Kind { LOG, LEAF, PLANT, TOOL }
    record Task(Kind kind,BlockPos position){}
    private record Work(CityLifeState state,Object demand,UUID worker,String donor,Task task,BlockState block,
                        ItemStack axe,MunicipalOrePolicy.Work progress){}
    private static final WeakHashMap<ServerLevel,LinkedHashMap<String,Work>> WORK=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,LinkedHashMap<String,Work>> REGIONAL_WORK=new WeakHashMap<>();
    private record RegionalDemand(UUID job,int cursor,Item product){}
    /** Distinguish current real wood output from wood for a stone tool.
     * Transient attendance only; the original project remains authoritative. */
    record ConstructionOutputDemand(MunicipalRegionalStoneSupply.ConstructionDemand need){}

    private MunicipalTimberSupply(){}

    private static int ordinarySlot(List<ItemStack> stock,Item type){
        for(int i=0;i<stock.size();i++){
            var item=stock.get(i);
            if(MunicipalRepairSupply.matches(item,type)&&item.getCount()<=item.getMaxStackSize())return i;
        }
        return -1;
    }
    private static int axeSlot(List<ItemStack> stock){
        for(int i=0;i<stock.size();i++){
            var axe=stock.get(i);
            if(!axe.is(Items.IRON_AXE)||axe.getCount()!=1||axe.getDamageValue()<0||axe.getDamageValue()>=axe.getMaxDamage())continue;
            var expected=new ItemStack(Items.IRON_AXE);expected.setDamageValue(axe.getDamageValue());
            if(ItemStack.matches(axe,expected))return i;
        }
        return -1;
    }
    private static boolean cellSafe(ServerLevel level,InfrastructurePlan.Facility donor,BlockPos p){
        return MunicipalTimberYard.plantCell(donor,p)&&level.hasChunkAt(p)
                &&!level.isOutsideBuildHeight(p)&&level.getWorldBorder().isWithinBounds(p)
                &&!TrainingService.blocksAt(level,p)&&!TournamentService.protectedBlock(level,p)
                &&level.getBlockEntity(p)==null;
    }
    private static boolean plotReady(ServerLevel level,InfrastructurePlan.Facility donor){
        if(!level.getServer().isSameThread()||!MunicipalTimberYard.supports(donor)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return false;
        var b=donor.footprint();int y=donor.groundY()+MunicipalTimberYard.CAP;
        // A damaged cap or unloaded plot is not permission to harvest an
        // unbounded tree. The width is below one chunk; corners cover its chunks.
        for(int x:new int[]{MunicipalTimberYard.MIN_X,MunicipalTimberYard.MAX_X})
            for(int z:new int[]{MunicipalTimberYard.MIN_Z,MunicipalTimberYard.MAX_Z}){
                var p=new BlockPos(b.minX()+x,y,b.minZ()+z);
                if(!level.hasChunkAt(p)||level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return false;
            }
        for(int x=MunicipalTimberYard.MIN_X;x<=MunicipalTimberYard.MAX_X;x++)
            for(int z=MunicipalTimberYard.MIN_Z;z<=MunicipalTimberYard.MAX_Z;z++)
                if(!level.getBlockState(new BlockPos(b.minX()+x,y,b.minZ()+z)).is(Blocks.LIGHT_BLUE_STAINED_GLASS))return false;
        return true;
    }
    /** Only missing timber for a feasible single current barrel can initiate
     * this work. If even three extra logs cannot finish, don't cut a tree. */
    private static boolean missingWood(ServerLevel level,List<ItemStack> stock){return missingWood(level,stock,Items.BARREL);}
    private static List<ItemStack> firstBatch(ServerLevel level,Item product,List<ItemStack> stock){
        return product==Items.BARREL?MunicipalRepairProduction.reserveBarrelFirstBatch(level,stock):
                MunicipalRepairProduction.regionalHardwareFirstBatch(level,product,stock);
    }
    private static boolean missingWood(ServerLevel level,List<ItemStack> stock,Item product){
        if(product==Items.OAK_LOG)return MunicipalRawSupply.count(stock,Items.OAK_LOG)==0;
        if(MunicipalRawSupply.count(stock,product)>0||firstBatch(level,product,stock)!=null)return false;
        for(int n=1;n<=3;n++){
            var prospective=new ArrayList<>(stock);
            if(MunicipalRawSupply.insert(prospective,new ItemStack(Items.OAK_LOG,n))
                    &&firstBatch(level,product,prospective)!=null)return true;
        }
        return false;
    }
    static Task task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,BarrelBlockEntity stock){
        if(!donor.municipalTimberSupplier()||stock==null||stock.getContainerSize()!=27||!plotReady(level,donor)
                ||MunicipalRepairSupply.storage(level,state,donor)!=stock)return null;
        return taskWithStock(level,donor,MunicipalRawSupply.snapshot(stock));
    }
    /** Read-only exact shortfall, admitted only when those real ingots would
     * unlock one tool and actionable native timber work for this reserve.
     * Never consumes an item or presumes the upstream source owns it. */
    static int ironNeed(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,BarrelBlockEntity stock){
        if(!donor.municipalTimberSupplier()||stock==null||stock.getContainerSize()!=27||!plotReady(level,donor)
                ||MunicipalRepairSupply.storage(level,state,donor)!=stock)return 0;
        var before=MunicipalRawSupply.snapshot(stock);
        if(axeSlot(before)>=0||!missingWood(level,before))return 0;
        int missing=3-MunicipalRawSupply.count(before,Items.IRON_INGOT);
        if(missing<=0)return 0;
        var prospective=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(prospective,new ItemStack(Items.IRON_INGOT,missing)))return 0;
        var task=taskWithStock(level,donor,prospective);
        return task!=null&&task.kind()==Kind.TOOL?missing:0;
    }
    /** Read-only combined seed/tool dependency. -1 means no feasible seed
     * request; zero means local tool/recipe suffices; 1..3 means the seed
     * additionally requires that complete ordinary iron shortfall from a
     * real eligible public donor before custody can be admitted.
     * Simulated items never enter live inventory. */
    static int seedIronNeed(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,BarrelBlockEntity stock){
        if(!donor.municipalTimberSupplier()||stock==null||stock.getContainerSize()!=27||!plotReady(level,donor)
                ||MunicipalRepairSupply.storage(level,state,donor)!=stock)return -1;
        var before=MunicipalRawSupply.snapshot(stock);
        if(ordinarySlot(before,Items.OAK_SAPLING)>=0||taskWithStock(level,donor,before)!=null)return -1;
        var withSeed=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(withSeed,new ItemStack(Items.OAK_SAPLING)))return -1;
        var task=taskWithStock(level,donor,withSeed);
        if(task!=null&&(task.kind()==Kind.PLANT||task.kind()==Kind.TOOL))return 0;
        if(axeSlot(before)>=0)return -1;
        int missing=3-MunicipalRawSupply.count(before,Items.IRON_INGOT);
        if(missing<=0||missing>3)return -1;
        var ironOnly=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(ironOnly,new ItemStack(Items.IRON_INGOT,missing))
                ||taskWithStock(level,donor,ironOnly)!=null)return -1;
        // Prove the combined path in actual delivery order: seed then iron.
        if(!MunicipalRawSupply.insert(withSeed,new ItemStack(Items.IRON_INGOT,missing)))return -1;
        task=taskWithStock(level,donor,withSeed);
        return task!=null&&task.kind()==Kind.TOOL?missing:-1;
    }
    private static boolean station(ServerLevel level,InfrastructurePlan.Facility donor){
        return donor.regionalForestry()?MunicipalRegionalProduction.workpoint(level,donor,Items.FURNACE)!=null:
                MunicipalStorageRecovery.reserveStation(level,donor);
    }
    static Task regionalTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,
                             BarrelBlockEntity stock,Item product){
        if(!donor.regionalForestry()||(product!=Items.CRAFTING_TABLE&&product!=Items.LECTERN&&product!=Items.FURNACE)
                ||stock==null||stock.getContainerSize()!=27||!plotReady(level,donor)
                ||MunicipalRegionalProduction.workpoint(level,donor,product)==null
                ||MunicipalStorageRecovery.donorStock(level,state,donor)!=stock)return null;
        return regionalTaskWithStock(level,donor,MunicipalRawSupply.snapshot(stock),product);
    }
    /** Detached upstream iron feasibility proof only. No live inventory
     * authority or work receipt is obtained by simulating the stock. */
    static Task regionalTaskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,Item product){
        if(!donor.regionalForestry()||(product!=Items.CRAFTING_TABLE&&product!=Items.LECTERN&&product!=Items.FURNACE)
                ||stock.size()!=27||!plotReady(level,donor)||MunicipalRegionalProduction.workpoint(level,donor,product)==null)return null;
        return taskWithStock(level,donor,stock,product);
    }
    /** Reuse the same real tree/seed/axe for the exact current construction
     * tool shortage. No RepairJob, hypothetical tree yield or stock owner. */
    static Task constructionTaskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,
                                          MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand==null||!donor.regionalForestry()||stock.size()!=27||!plotReady(level,donor)
                ||MunicipalRegionalProduction.workpoint(level,donor,Items.FURNACE)==null)return null;
        return taskWithStock(level,donor,stock,Items.COBBLESTONE,demand);
    }
    static ConstructionOutputDemand constructionOutputDemand(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                                             InfrastructurePlan.Facility donor){
        if(donor==null||!donor.regionalForestry())return null;
        var need=MunicipalRegionalStoneSupply.constructionInputDemand(level,state,plan,donor,"minecraft:oak_log");
        return need==null?null:new ConstructionOutputDemand(need);
    }
    static Task constructionOutputTaskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,
                                                ConstructionOutputDemand demand){
        if(demand==null||!donor.regionalForestry()||stock.size()!=27||!plotReady(level,donor)
                ||MunicipalRegionalProduction.workpoint(level,donor,Items.FURNACE)==null)return null;
        // One genuine log is bounded positive progress for the same current
        // recipe. Existing freight owns its exact live count and paid custody;
        // the original receiving workshop alone makes planks and sticks.
        return taskWithStock(level,donor,stock,Items.OAK_LOG);
    }
    private static boolean woodPath(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,
                                    MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand!=null)return MunicipalRegionalStoneSupply.constructionTask(level,donor,stock,demand)!=null
                ||MunicipalRegionalStoneSupply.constructionReplacementBatch(level,donor,stock,demand)!=null
                ||MunicipalRegionalIronSupply.constructionPlan(level,donor,stock,demand)!=null
                ||MunicipalRegionalStoneSupply.constructionOreTask(level,donor,stock,demand)!=null;
        return MunicipalRawSupply.count(stock,Items.FURNACE)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,stock)!=null
                ||MunicipalRegionalStoneSupply.task(level,donor,stock)!=null
                ||MunicipalRegionalStoneSupply.replacementBatch(level,donor,stock)!=null
                ||MunicipalRegionalIronSupply.plan(level,donor,stock,Items.FURNACE)!=null
                ||MunicipalRegionalStoneSupply.oreTask(level,donor,stock,Items.FURNACE)!=null;
    }
    private static boolean missingWood(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,Item product,
                                       MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand==null&&product!=Items.FURNACE)return missingWood(level,stock,product);
        // These existing furnace/construction selectors never call timber.
        // Project at most three logs solely to prove the current tool path;
        // only native harvest below can put a real log into the barrel.
        if(woodPath(level,donor,stock,demand))return false;
        for(int n=1;n<=3;n++){
            var prospective=new ArrayList<>(stock);
            if(MunicipalRawSupply.insert(prospective,new ItemStack(Items.OAK_LOG,n))
                    &&woodPath(level,donor,prospective,demand))return true;
        }
        return false;
    }
    private static Task taskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> before){
        return taskWithStock(level,donor,before,Items.BARREL);
    }
    private static Task taskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> before,Item product){
        return taskWithStock(level,donor,before,product,null);
    }
    private static Task taskWithStock(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> before,Item product,
                                      MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(!missingWood(level,donor,before,product,demand))return null;
        var root=MunicipalTimberYard.root(donor);
        if(!cellSafe(level,donor,root)||!level.getBlockState(root.below()).is(Blocks.DIRT))return null;
        var b=donor.footprint();Task log=null,leaf=null;boolean tree=false;
        for(int h=1;h<MunicipalTimberYard.CAP;h++)
            for(int x=MunicipalTimberYard.MIN_X+1;x<MunicipalTimberYard.MAX_X;x++)
                for(int z=MunicipalTimberYard.MIN_Z+1;z<MunicipalTimberYard.MAX_Z;z++){
                    var p=new BlockPos(b.minX()+x,donor.groundY()+h,b.minZ()+z);
                    var actual=level.getBlockState(p);
                    if(actual.is(Blocks.OAK_LOG)||actual.is(Blocks.OAK_LEAVES))tree=true;
                    // No aerial movement, ladder shortcut or remote breaking.
                    if(h>6)continue;
                    if(log==null&&actual.is(Blocks.OAK_LOG)&&cellSafe(level,donor,p))log=new Task(Kind.LOG,p);
                    if(leaf==null&&actual.is(Blocks.OAK_LEAVES)&&!actual.getValue(LeavesBlock.PERSISTENT)&&cellSafe(level,donor,p))
                        leaf=new Task(Kind.LEAF,p);
                }
        // An existing usable axe wins. Only replace an absent tool when
        // a complete native recipe and actual local plant work remain feasible.
        boolean needsTool=axeSlot(before)<0;
        List<ItemStack> effective=before;
        if(needsTool){
            if(!station(level,donor))return null;
            var path=MunicipalRepairProduction.timberToolPath(level,before);
            if(path==null||axeSlot(path.finished())<0||!missingWood(level,donor,path.finished(),product,demand))return null;
            effective=path.finished();
        }
        // Real native leaf loot replenishes seeds locally; storage recovery
        // handles external finite seeds. Never harvest decorative persistent leaves.
        Task next=null;
        if(leaf!=null&&ordinarySlot(effective,Items.OAK_SAPLING)<0
                &&MunicipalRawSupply.insert(new ArrayList<>(effective),new ItemStack(Items.OAK_SAPLING)))next=leaf;
        else if(log!=null&&MunicipalRawSupply.insert(new ArrayList<>(effective),new ItemStack(Items.OAK_LOG)))next=log;
        else if(!tree&&level.getBlockState(root).isAir()&&ordinarySlot(effective,Items.OAK_SAPLING)>=0){
            var unit=MunicipalRepairUnit.resolve(donor,root,Blocks.OAK_SAPLING.defaultBlockState());
            if(MunicipalRepairUnit.blocked(level,donor,unit)==null)next=new Task(Kind.PLANT,root);
        }
        return next!=null&&needsTool?new Task(Kind.TOOL,MunicipalStorageRecovery.reserveBench(donor)):next;
    }
    /** The only caller is the current original storage assignment. It
     * separately proves exact target, donor selection and existing worker. */
    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility donor,
                        Civilian worker,BarrelBlockEntity stock){
        if(state.reconstructionCommit||job==null||state.repairs.get(job.id)!=job||job.complete()||job.writing
                ||job.repairCargo!=null||!worker.id.equals(job.repairWorker)||state.civilian(worker.id)!=worker
                ||worker.job!=Job.ENGINEER||worker.health<16||worker.recoveryUntil>=0||worker.trip!=null
                ||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING||!donor.id().equals(worker.location)
                ||!CityRepairCrew.incidentFree(state,worker)||CityRepairProcurement.carriedJob(state,worker)!=null)return false;
        return perform(level,state,job.id,donor,worker,stock,task(level,state,donor,stock),Items.BARREL,WORK);
    }

    /** Regional clerks use the very same native work path, but never borrow
     * the original engineer's transient attendance or barrel repair claim. */
    static boolean regionalWork(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility donor,
                                Civilian worker,BarrelBlockEntity stock,Item product){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||plan==null||job==null||worker==null
                ||MunicipalRegionalProduction.currentDemand(level,state,plan,product)!=job
                ||!donor.equals(MunicipalRegionalProduction.donor(level,state,plan,worker)))return false;
        return perform(level,state,new RegionalDemand(job.id,job.cursor,product),donor,worker,stock,
                regionalTask(level,state,donor,stock,product),product,REGIONAL_WORK);
    }
    static boolean constructionWork(ServerLevel level,CityLifeState state,MunicipalRegionalStoneSupply.ConstructionDemand demand,
                                    InfrastructurePlan.Facility donor,Civilian worker,BarrelBlockEntity stock){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||plan==null||demand==null||worker==null||stock==null||stock.getContainerSize()!=27
                ||!demand.equals(MunicipalRegionalStoneSupply.constructionDemand(level,state,plan,donor))
                ||!donor.equals(MunicipalRegionalProduction.donor(level,state,plan,worker))
                ||MunicipalStorageRecovery.donorStock(level,state,donor)!=stock)return false;
        return perform(level,state,demand,donor,worker,stock,
                constructionTaskWithStock(level,donor,MunicipalRawSupply.snapshot(stock),demand),Items.COBBLESTONE,REGIONAL_WORK);
    }
    static boolean constructionOutputWork(ServerLevel level,CityLifeState state,ConstructionOutputDemand demand,
                                          InfrastructurePlan.Facility donor,Civilian worker,BarrelBlockEntity stock){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||plan==null||demand==null||worker==null||stock==null||stock.getContainerSize()!=27
                ||!demand.equals(constructionOutputDemand(level,state,plan,donor))
                ||!donor.equals(MunicipalRegionalProduction.donor(level,state,plan,worker))
                ||MunicipalStorageRecovery.donorStock(level,state,donor)!=stock)return false;
        return perform(level,state,demand,donor,worker,stock,
                constructionOutputTaskWithStock(level,donor,MunicipalRawSupply.snapshot(stock),demand),Items.OAK_LOG,REGIONAL_WORK);
    }
    private static boolean perform(ServerLevel level,CityLifeState state,Object demand,InfrastructurePlan.Facility donor,
                                   Civilian worker,BarrelBlockEntity stock,Task task,Item product,
                                   WeakHashMap<ServerLevel,LinkedHashMap<String,Work>> attendance){
        var body=CityLifeService.transitBody(level,worker.id);
        var active=attendance.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(task==null||!CityRepairCrew.present(level,body,donor,task.position())||body.isOnFire()||body.isInWater()){
            var old=active.get(donor.id());if(old!=null&&old.state()==state&&old.worker().equals(worker.id))active.remove(donor.id());
            return false;
        }
        var before=MunicipalRawSupply.snapshot(stock);
        if(task.kind()==Kind.TOOL){
            if(axeSlot(before)>=0||!station(level,donor))return false;
            var path=MunicipalRepairProduction.timberToolPath(level,before);
            if(path==null||axeSlot(path.finished())<0||!missingWood(level,donor,path.finished(),product,
                        demand instanceof MunicipalRegionalStoneSupply.ConstructionDemand construction?construction:null)
                    ||MunicipalRepairSupply.storage(level,state,donor)!=stock||!MunicipalRawSupply.unchanged(stock,before))return false;
            active.remove(donor.id());state.reconstructionCommit=true;
            try{MunicipalRawSupply.commit(stock,before,path.first());return true;}
            finally{try{changed(level,state);}finally{state.reconstructionCommit=false;}}
        }
        if(task.kind()==Kind.PLANT){
            int slot=ordinarySlot(before,Items.OAK_SAPLING);if(slot<0)return false;
            active.remove(donor.id());state.reconstructionCommit=true;
            try{
                var required=new MunicipalRepairSupply.Required(Items.OAK_SAPLING,Blocks.OAK_SAPLING.defaultBlockState());
                var unit=MunicipalRepairUnit.resolve(donor,task.position(),required.replacement());
                return MunicipalRepairSupply.consumeForWrite(level,new MunicipalRepairSupply.Input(
                        MunicipalRepairSupply.locker(donor),stock,slot,required),MunicipalRepairUnit.attempt(level,donor,unit));
            }finally{try{changed(level,state);}finally{state.reconstructionCommit=false;}}
        }
        int slot=axeSlot(before);if(slot<0)return false;
        var axe=before.get(slot);var block=level.getBlockState(task.position());long now=level.getGameTime();
        if(!active.containsKey(donor.id())&&active.size()>=InfrastructurePlan.MAX_MUNICIPAL_SITES){
            active.entrySet().removeIf(e->e.getValue().state()!=state||now<e.getValue().progress().last()
                    ||now-e.getValue().progress().last()>MunicipalOrePolicy.MAX_GAP);
            if(active.size()>=InfrastructurePlan.MAX_MUNICIPAL_SITES)return false;
        }
        var old=active.get(donor.id());
        if(old!=null&&old.state()==state&&!old.worker().equals(worker.id)&&now>=old.progress().last()
                &&now-old.progress().last()<=MunicipalOrePolicy.MAX_GAP)return false;
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state()==state&&old.demand().equals(demand)
                &&old.worker().equals(worker.id)&&old.donor().equals(donor.id())&&old.task().equals(task)
                &&old.block().equals(block)&&ItemStack.matches(old.axe(),axe)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){
            active.put(donor.id(),new Work(state,demand,worker.id,donor.id(),task,block,axe.copy(),progress));return false;
        }
        active.remove(donor.id());var pos=task.position();
        if(!cellSafe(level,donor,pos)||!level.getEntities((Entity)null,new AABB(pos),
                e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty())return false;
        var drops=Block.getDrops(block,level,pos,null,body,axe);
        if(task.kind()==Kind.LOG&&(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),Items.OAK_LOG)
                ||drops.getFirst().getCount()!=1))return false;
        var after=new ArrayList<>(before);var worn=axe.copy();int wear=worn.getDamageValue()+1;
        if(wear>=worn.getMaxDamage())after.set(slot,ItemStack.EMPTY);
        else{worn.setDamageValue(wear);after.set(slot,worn);}
        for(var drop:drops){
            if(task.kind()==Kind.LEAF&&!(MunicipalRepairSupply.matches(drop,Items.OAK_SAPLING)
                    ||MunicipalRepairSupply.matches(drop,Items.STICK)||MunicipalRepairSupply.matches(drop,Items.APPLE)))return false;
            if(!MunicipalRawSupply.insert(after,drop))return false;
        }
        if(!MunicipalRawSupply.unchanged(stock,before)||!block.equals(level.getBlockState(pos))
                ||MunicipalRepairSupply.storage(level,state,donor)!=stock)return false;
        state.reconstructionCommit=true;
        try{
            // Like the original ore path, remove the real native block before
            // publishing its exact loot. Never publish against a replaced stock owner.
            try{level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
            finally{
                if(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null
                        &&MunicipalRepairSupply.storage(level,state,donor)==stock
                        &&MunicipalRawSupply.unchanged(stock,before)){
                    MunicipalRawSupply.commit(stock,before,after);changed(level,state);
                }
            }
            return MunicipalRawSupply.unchanged(stock,after);
        }finally{state.reconstructionCommit=false;}
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    static void stopRegional(ServerLevel level){REGIONAL_WORK.remove(level);}
    static void stopped(ServerLevel level){WORK.remove(level);stopRegional(level);}
}
