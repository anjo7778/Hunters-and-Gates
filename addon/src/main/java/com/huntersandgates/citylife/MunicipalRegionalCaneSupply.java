package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalRegionalCaneYard;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

/** Real native sugar cane growth and top-stalk harvesting for one current
 * lectern repair or funded construction input. No forced random ticks,
 * automatic item grants or new work clock. */
final class MunicipalRegionalCaneSupply {
    private MunicipalRegionalCaneSupply(){}
    enum Kind { HARVEST, PLANT }
    record Task(Kind kind,BlockPos position){}

    private static boolean safe(ServerLevel level,BlockPos p){
        return level.hasChunkAt(p)&&!level.isOutsideBuildHeight(p)&&level.getWorldBorder().isWithinBounds(p)
                &&!TrainingService.blocksAt(level,p)&&!TournamentService.protectedBlock(level,p)
                &&level.getBlockEntity(p)==null;
    }
    private static boolean ready(ServerLevel level,BlockPos root){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(!level.hasChunkAt(root.offset(x,0,z)))return false;
        var water=MunicipalRegionalCaneYard.water(root);
        if(!safe(level,root.below())||!safe(level,water)
                ||!level.getBlockState(root.below()).is(Blocks.DIRT)
                ||!level.getBlockState(water).is(Blocks.WATER)
                ||!level.getFluidState(water).isSource())return false;
        for(int h=0;h<=3;h++)if(!safe(level,root.above(h)))return false;
        return true;
    }
    private static boolean clear(ServerLevel level,BlockPos p){
        return level.getEntities((Entity)null,new AABB(p),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    private static int deficit(List<ItemStack> stock){
        if(MunicipalRawSupply.count(stock,Items.LECTERN)>0||MunicipalRawSupply.count(stock,Items.BOOKSHELF)>0)return 0;
        int books=Math.max(0,3-MunicipalRawSupply.count(stock,Items.BOOK));
        int paper=Math.max(0,3*books-MunicipalRawSupply.count(stock,Items.PAPER));
        return Math.max(0,3*((paper+2)/3)-MunicipalRawSupply.count(stock,Items.SUGAR_CANE));
    }
    /** A complete final path is required after the missing native cane.
     * Concurrent wood deficiency is admitted only through the existing
     * actual regional forestry plan, not by assuming free timber or leather. */
    private static boolean feasible(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before){
        int missing=deficit(before);
        if(missing<=0||missing>9)return false;
        var projected=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(projected,new ItemStack(Items.SUGAR_CANE,missing)))return false;
        return MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.LECTERN,projected)!=null
                ||MunicipalTimberSupply.regionalTaskWithStock(level,f,projected,Items.LECTERN)!=null;
    }
    static Task plan(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before){
        if(!level.getServer().isSameThread()||!f.regionalCane()||before.size()!=27
                ||MunicipalRegionalProduction.workpoint(level,f,Items.LECTERN)==null
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.LECTERN,before)!=null
                ||!feasible(level,f,before))return null;
        return nativeTask(level,f,before,stock->feasible(level,f,stock));
    }
    static MunicipalRegionalStoneSupply.ConstructionDemand constructionDemand(ServerLevel level,CityLifeState state,
            InfrastructurePlan plan,InfrastructurePlan.Facility donor){
        return donor!=null&&donor.regionalCane()
                ?MunicipalRegionalStoneSupply.constructionProjectDemand(level,state,plan,donor,"minecraft:sugar_cane"):null;
    }
    /** The same three native stems and storage owner supply the bounded
     * current consumer shortage, after retaining hardware and seed stock. */
    static Task constructionPlan(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,int shortage){
        if(!level.getServer().isSameThread()||!f.regionalCane()||before.size()!=27
                ||MunicipalRegionalProduction.workpoint(level,f,Items.LECTERN)==null
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||!MunicipalConstructionCanePolicy.needsHarvest(MunicipalRawSupply.count(before,Items.SUGAR_CANE),shortage))return null;
        return nativeTask(level,f,before,stock->MunicipalConstructionCanePolicy.needsHarvest(
                MunicipalRawSupply.count(stock,Items.SUGAR_CANE),shortage));
    }
    static Task constructionTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,
            BarrelBlockEntity stock,MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand==null||stock==null||MunicipalStorageRecovery.donorStock(level,state,f)!=stock)return null;
        return constructionPlan(level,f,MunicipalRawSupply.snapshot(stock),demand.count());
    }
    static int constructionOffer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,
            InfrastructurePlan.Facility destination,ItemStack held,int wanted){
        if(!donor.regionalCane()||!held.is(Items.SUGAR_CANE))return wanted;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var source=MunicipalRegionalStoneSupply.constructionSource(level,state,plan);
        if(source==null||!source.equals(destination)||!plan.regionalRecoveryDonors().contains(donor)
                ||!plan.municipalFreightOrigin(donor,source)||!MunicipalRepairSupply.matches(held,Items.SUGAR_CANE))return 0;
        var stock=MunicipalStorageRecovery.donorStock(level,state,donor);if(stock==null)return 0;
        return MunicipalConstructionCanePolicy.offer(MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),Items.SUGAR_CANE),
                held.getCount(),wanted);
    }
    private static Task nativeTask(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,
                                   java.util.function.Predicate<List<ItemStack>> stillNeeded){
        boolean live=false;BlockPos empty=null;
        for(var root:MunicipalRegionalCaneYard.roots(f)){
            if(!ready(level,root))continue;
            var base=level.getBlockState(root);
            if(base.is(Blocks.SUGAR_CANE)&&base.canSurvive(level,root)){
                live=true;
                if(!level.getBlockState(root.above()).is(Blocks.SUGAR_CANE))continue;
                var top=level.getBlockState(root.above(2)).is(Blocks.SUGAR_CANE)?root.above(2):root.above();
                // Remove only the top stalk. Do not break a column, spawn
                // overflow loot, or consume its renewable base.
                if(level.getBlockState(top.above()).isAir()&&clear(level,top)
                        &&MunicipalRawSupply.insert(new ArrayList<>(before),new ItemStack(Items.SUGAR_CANE)))
                    return new Task(Kind.HARVEST,top);
            }else if(empty==null&&base.isAir()&&level.getBlockState(root.above()).isAir()
                    &&level.getBlockState(root.above(2)).isAir()){
                var unit=MunicipalRepairUnit.resolve(f,root,Blocks.SUGAR_CANE.defaultBlockState());
                if(MunicipalRepairUnit.blocked(level,f,unit)==null)empty=root;
            }
        }
        // Wait for existing native growth. Replant only if there is no
        // surviving ready stem, and consume one actual held cane.
        if(live||empty==null)return null;
        var afterSeed=new ArrayList<>(before);
        if(!MunicipalRawSupply.remove(afterSeed,Items.SUGAR_CANE,1)||!stillNeeded.test(afterSeed))return null;
        return new Task(Kind.PLANT,empty);
    }

    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,
                        Civilian person,Villager body,BarrelBlockEntity stock,Task requested){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||job==null||infrastructure==null||requested==null
                ||MunicipalRegionalProduction.currentDemand(level,state,infrastructure,Items.LECTERN)!=job)return false;
        return perform(level,state,infrastructure,f,person,body,stock,requested,before->plan(level,f,before));
    }
    static boolean constructionWork(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,
            Civilian person,Villager body,BarrelBlockEntity stock,MunicipalRegionalStoneSupply.ConstructionDemand demand,Task requested){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||infrastructure==null||demand==null||requested==null
                ||!demand.equals(constructionDemand(level,state,infrastructure,f)))return false;
        return perform(level,state,infrastructure,f,person,body,stock,requested,before->constructionPlan(level,f,before,demand.count()));
    }
    private static boolean perform(ServerLevel level,CityLifeState state,InfrastructurePlan infrastructure,
            InfrastructurePlan.Facility f,Civilian person,Villager body,BarrelBlockEntity stock,Task requested,
            java.util.function.Function<List<ItemStack>,Task> planner){
        if(state.reconstructionCommit||person==null||!f.equals(MunicipalRegionalProduction.donor(level,state,infrastructure,person))
                ||body!=CityLifeService.transitBody(level,person.id)
                ||!CityRepairCrew.present(level,body,f,requested.position())||body.isOnFire()||body.isInWater()
                ||MunicipalStorageRecovery.donorStock(level,state,f)!=stock)return false;
        var before=MunicipalRawSupply.snapshot(stock);
        if(!requested.equals(planner.apply(before))||!MunicipalRawSupply.unchanged(stock,before))return false;
        var pos=requested.position();
        if(requested.kind()==Kind.PLANT){
            int slot=-1;
            for(int i=0;i<before.size();i++)if(MunicipalRepairSupply.matches(before.get(i),Items.SUGAR_CANE)
                    &&before.get(i).getCount()<=before.get(i).getMaxStackSize()){slot=i;break;}
            if(slot<0)return false;
            var required=new MunicipalRepairSupply.Required(Items.SUGAR_CANE,Blocks.SUGAR_CANE.defaultBlockState());
            var unit=MunicipalRepairUnit.resolve(f,pos,required.replacement());
            state.reconstructionCommit=true;
            try{return MunicipalRepairSupply.consumeForWrite(level,new MunicipalRepairSupply.Input(
                    MunicipalRepairSupply.locker(f),stock,slot,required),MunicipalRepairUnit.attempt(level,f,unit));}
            finally{try{state.changed();SocietyServices.changed(level.getServer());}finally{state.reconstructionCommit=false;}}
        }
        var block=level.getBlockState(pos);var drops=Block.getDrops(block,level,pos,null,body,ItemStack.EMPTY);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),Items.SUGAR_CANE)||drops.getFirst().getCount()!=1)return false;
        var after=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,drops.getFirst())||!MunicipalRawSupply.unchanged(stock,before)
                ||!block.equals(level.getBlockState(pos)))return false;
        state.reconstructionCommit=true;
        try{
            try{level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
            finally{
                if(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null
                        &&MunicipalStorageRecovery.donorStock(level,state,f)==stock
                        &&MunicipalRawSupply.unchanged(stock,before)){
                    MunicipalRawSupply.commit(stock,before,after);
                    state.changed();SocietyServices.changed(level.getServer());
                }
            }
            return MunicipalRawSupply.unchanged(stock,after);
        }finally{state.reconstructionCommit=false;}
    }
}
