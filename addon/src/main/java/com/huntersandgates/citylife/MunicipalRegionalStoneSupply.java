package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.RepairJob;
import com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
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

/** Only the original regional manufacturing demand may extract actual
 * finite stockpile blocks. Native loot, tool wear and observed attendance
 * own the receipt. There is no automatic respawn or remote mining. */
final class MunicipalRegionalStoneSupply {
    private MunicipalRegionalStoneSupply(){}
    private record Attendance(CityLifeState state,UUID job,int cursor,String donor,UUID worker,BlockPos cell,
                              ItemStack tool,MunicipalOrePolicy.Work progress){}
    private record Extraction(BlockPos cell,int slot){}
    private static final WeakHashMap<ServerLevel,Attendance> WORK=new WeakHashMap<>();

    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        return MunicipalRegionalStoneYard.cell(f,pos)&&level.hasChunkAt(pos)
                &&!level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                &&!TrainingService.blocksAt(level,pos)&&!TournamentService.protectedBlock(level,pos)
                &&level.getBlockEntity(pos)==null&&level.getBlockState(pos).is(Blocks.STONE)
                &&level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    private static ItemStack worn(ItemStack original,int amount){
        var copy=original.copy();int damage=copy.getDamageValue()+amount;
        if(damage>=copy.getMaxDamage())return ItemStack.EMPTY;
        copy.setDamageValue(damage);return copy;
    }
    /** Detached proof that the current entire furnace shortage can be met
     * with real remaining safe stone cells, tool durability and stock space.
     * Actual native loot is still checked at every extraction. */
    static BlockPos task(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        var plan=extraction(level,f,stock);
        return plan==null?null:plan.cell();
    }
    private static Extraction extraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        if(!level.getServer().isSameThread()||!f.regionalExtraction()||stock.size()!=27
                ||MunicipalRawSupply.count(stock,Items.FURNACE)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,stock)!=null)return null;
        int missing=8-MunicipalRawSupply.count(stock,Items.COBBLESTONE);
        if(missing<=0||missing>8)return null;
        var cells=MunicipalRegionalStoneYard.cells(f).stream().filter(pos->safe(level,f,pos)).toList();
        if(cells.size()<missing)return null;
        // Do not let an insufficiently durable earlier slot conceal a
        // suitable later pickaxe. Keep all unrelated or worn tools intact.
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<missing)continue;
            var eligible=cells.stream().filter(pos->tool.isCorrectToolForDrops(level.getBlockState(pos))).toList();
            if(eligible.size()<missing)continue;
            var projected=new ArrayList<>(stock);boolean fits=true;
            for(int n=1;n<=missing;n++){
                projected.set(slot,worn(tool,n));
                if(!MunicipalRawSupply.insert(projected,new ItemStack(Items.COBBLESTONE))){fits=false;break;}
            }
            if(fits&&MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,projected)!=null)
                return new Extraction(eligible.getFirst(),slot);
        }
        return null;
    }
    /** Return only the first actual recipe batch after proving a complete
     * replacement pickaxe, all remaining extraction, and final furnace.
     * Existing usable tools and complete hardware recipes always win. */
    static List<ItemStack> replacementBatch(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before){
        if(!f.regionalExtraction()||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||MunicipalRawSupply.count(before,Items.FURNACE)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,before)!=null
                ||extraction(level,f,before)!=null)return null;
        var tool=MunicipalRepairProduction.regionalPickaxePath(level,before);
        return tool!=null&&extraction(level,f,tool.finished())!=null?tool.first():null;
    }
    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        var extraction=extraction(level,f,before);
        if(state.reconstructionCommit||job==null||infrastructure==null||extraction==null||!pos.equals(extraction.cell())
                ||MunicipalRegionalProduction.currentDemand(level,state,infrastructure,Items.FURNACE)!=job
                ||!f.equals(MunicipalRegionalProduction.donor(level,state,infrastructure,person))
                ||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||!CityRepairCrew.present(level,body,f,pos)||body.isOnFire()||body.isInWater()
                ||MunicipalStorageRecovery.donorStock(level,state,f)!=barrel||!MunicipalRawSupply.unchanged(barrel,before)){
            WORK.remove(level);return false;
        }
        int slot=extraction.slot();
        var tool=before.get(slot);long now=level.getGameTime();var old=WORK.get(level);
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state()==state&&old.job().equals(job.id)&&old.cursor()==job.cursor
                &&old.donor().equals(f.id())&&old.worker().equals(person.id)&&old.cell().equals(pos)
                &&ItemStack.matches(old.tool(),tool)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){
            WORK.put(level,new Attendance(state,job.id,job.cursor,f.id(),person.id,pos,tool.copy(),progress));return false;
        }
        WORK.remove(level);
        var block=level.getBlockState(pos);var drops=Block.getDrops(block,level,pos,null,body,tool);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),Items.COBBLESTONE)
                ||drops.getFirst().getCount()!=1)return false;
        var after=new ArrayList<>(before);after.set(slot,worn(tool,1));
        if(!MunicipalRawSupply.insert(after,drops.getFirst())||!safe(level,f,pos)
                ||!MunicipalRawSupply.unchanged(barrel,before)||!block.equals(level.getBlockState(pos)))return false;
        state.reconstructionCommit=true;
        try{
            try{level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
            finally{
                if(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null
                        &&MunicipalStorageRecovery.donorStock(level,state,f)==barrel
                        &&MunicipalRawSupply.unchanged(barrel,before)){
                    MunicipalRawSupply.commit(barrel,before,after);
                    state.changed();SocietyServices.changed(level.getServer());
                }
            }
            return MunicipalRawSupply.unchanged(barrel,after);
        }finally{state.reconstructionCommit=false;}
    }
    static void stopped(ServerLevel level){WORK.remove(level);}
}
