package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.RepairJob;
import com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard;
import com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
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
    private record Attendance(CityLifeState state,UUID job,int cursor,Item product,String donor,UUID worker,BlockPos cell,
                              int slot,BlockState block,ItemStack tool,MunicipalOrePolicy.Work progress){}
    private record Extraction(BlockPos cell,int slot,Block block,Item drop){}
    private static final WeakHashMap<ServerLevel,Attendance> WORK=new WeakHashMap<>();

    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        return safe(level,f,pos,Blocks.STONE);
    }
    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos,Block expected){
        var ore=MunicipalRegionalOreYard.resource(f,pos);
        return (expected==Blocks.STONE?MunicipalRegionalStoneYard.cell(f,pos):ore!=null&&ore.block==expected)
                &&level.hasChunkAt(pos)
                &&!level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                &&!TrainingService.blocksAt(level,pos)&&!TournamentService.protectedBlock(level,pos)
                &&level.getBlockEntity(pos)==null&&level.getBlockState(pos).is(expected)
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
                return new Extraction(eligible.getFirst(),slot,Blocks.STONE,Items.COBBLESTONE);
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
    /** Exact shortage of real raw iron and fuel upstream of the existing
     * smelting plan. The original tool must have enough durability for
     * every remaining ore/fuel cell; no circular new-tool assumption. */
    static BlockPos oreTask(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        var plan=oreExtraction(level,f,stock,product);
        return plan==null?null:plan.cell();
    }
    private static Extraction oreExtraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        if(!f.regionalOre()||MunicipalRegionalIronSupply.plan(level,f,stock,product)!=null)return null;
        var needs=MunicipalRegionalIronSupply.inputs(level,f,stock,product);
        if(needs==null)return null;
        int raw=Math.max(0,needs.raw()-MunicipalRawSupply.count(stock,Items.RAW_IRON));
        int coal=needs.fuel()&&MunicipalRawSupply.count(stock,Items.COAL)==0?1:0;
        int total=raw+coal;
        if(total<=0||raw>3)return null;
        var ironCells=MunicipalRegionalOreYard.cells(f,MunicipalRegionalOreYard.Resource.IRON).stream()
                .filter(pos->safe(level,f,pos,Blocks.IRON_ORE)).toList();
        var coalCells=MunicipalRegionalOreYard.cells(f,MunicipalRegionalOreYard.Resource.COAL).stream()
                .filter(pos->safe(level,f,pos,Blocks.COAL_ORE)).toList();
        if(ironCells.size()<raw||coalCells.size()<coal)return null;
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<total
                    ||raw>0&&!tool.isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState())
                    ||coal>0&&!tool.isCorrectToolForDrops(Blocks.COAL_ORE.defaultBlockState()))continue;
            var projected=new ArrayList<>(stock);boolean fits=true;
            // Simulate each exact one-item native loot receipt and wear.
            // Coal goes first so partial work never assumes already owned fuel.
            for(int n=1;n<=total;n++){
                projected.set(slot,worn(tool,n));
                if(!MunicipalRawSupply.insert(projected,new ItemStack(n<=coal?Items.COAL:Items.RAW_IRON))){fits=false;break;}
            }
            if(fits&&MunicipalRegionalIronSupply.plan(level,f,projected,product)!=null)
                return coal>0?new Extraction(coalCells.getFirst(),slot,Blocks.COAL_ORE,Items.COAL)
                        :new Extraction(ironCells.getFirst(),slot,Blocks.IRON_ORE,Items.RAW_IRON);
        }
        return null;
    }

    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos){
        return perform(level,state,job,f,person,body,barrel,before,pos,Items.FURNACE,extraction(level,f,before));
    }
    static boolean workOre(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos,Item product){
        return perform(level,state,job,f,person,body,barrel,before,pos,product,oreExtraction(level,f,before,product));
    }
    private static boolean perform(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos,Item product,Extraction extraction){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||job==null||infrastructure==null||extraction==null||!pos.equals(extraction.cell())
                ||MunicipalRegionalProduction.currentDemand(level,state,infrastructure,product)!=job
                ||!f.equals(MunicipalRegionalProduction.donor(level,state,infrastructure,person))
                ||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||body!=CityLifeService.transitBody(level,person.id)
                ||!CityRepairCrew.present(level,body,f,pos)||body.isOnFire()||body.isInWater()
                ||MunicipalStorageRecovery.donorStock(level,state,f)!=barrel||!MunicipalRawSupply.unchanged(barrel,before)){
            WORK.remove(level);return false;
        }
        int slot=extraction.slot();
        var tool=before.get(slot);var block=level.getBlockState(pos);long now=level.getGameTime();var old=WORK.get(level);
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state()==state&&old.job().equals(job.id)&&old.cursor()==job.cursor
                &&old.product()==product&&old.donor().equals(f.id())&&old.worker().equals(person.id)&&old.cell().equals(pos)
                &&old.slot()==slot&&old.block().equals(block)&&ItemStack.matches(old.tool(),tool)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){
            WORK.put(level,new Attendance(state,job.id,job.cursor,product,f.id(),person.id,pos,slot,block,tool.copy(),progress));return false;
        }
        WORK.remove(level);
        var drops=Block.getDrops(block,level,pos,null,body,tool);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),extraction.drop())
                ||drops.getFirst().getCount()!=1)return false;
        var after=new ArrayList<>(before);after.set(slot,worn(tool,1));
        if(!MunicipalRawSupply.insert(after,drops.getFirst())||!safe(level,f,pos,extraction.block())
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
