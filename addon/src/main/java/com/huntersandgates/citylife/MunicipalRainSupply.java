package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalRainCollector;
import com.huntersandgates.city.infrastructure.MunicipalReserveIntake;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Demand-only collection from the original rain cell or a versioned finite
 * commissioned reserve. Both use the same workshop stock and worker owner. */
final class MunicipalRainSupply {
    static final String WATER="minecraft:water_bucket",BUCKET="minecraft:bucket";
    private static final Set<ServerLevel> WRITING=Collections.newSetFromMap(new WeakHashMap<>());
    private record Water(BlockPos approach,BlockPos cell,BlockState original,BlockState empty){}
    private record Draw(MunicipalRepairSupply.Input input,Water water){}
    private MunicipalRainSupply(){}

    private static BarrelBlockEntity readyStock(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||source==null||!source.municipalRainSupplier())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||plan.repairSupplier().filter(source::equals).isEmpty())return null;
        return MunicipalRepairSupply.storage(level,state,source);
    }

    /** Prefer renewable native rainwater; the exact sealed reserve is a
     * finite fallback, usable only at the real powered pump. No source is
     * created here or inferred from a capacity number. */
    private static Water water(ServerLevel level,InfrastructurePlan.Facility source){
        var p=MunicipalRainCollector.position(source);
        if(level.hasChunkAt(p)&&level.getWorldBorder().isWithinBounds(p)
                &&!TrainingService.blocksAt(level,p)&&!com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                &&level.getBlockEntity(p)==null&&MunicipalWaterFixtures.waterLevel(level.getBlockState(p))==3)
            return new Water(p,p,level.getBlockState(p),Blocks.CAULDRON.defaultBlockState());
        var reserve=MunicipalReserveWater.availableCell(level,source);
        return reserve==null?null:new Water(MunicipalReserveIntake.pump(source),reserve,level.getBlockState(reserve),Blocks.AIR.defaultBlockState());
    }

    /** Existing native recipe and ore procurement make a bucket only against
     * a physically available water source and absent finished/empty stock. */
    static boolean needsBucket(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=readyStock(level,state,source);
        if(barrel==null||water(level,source)==null)return false;
        var stock=MunicipalRawSupply.snapshot(barrel);
        return MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0&&MunicipalRawSupply.count(stock,Items.BUCKET)==0;
    }
    private static Draw prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=readyStock(level,state,source);if(barrel==null)return null;
        var selected=water(level,source);if(selected==null)return null;
        var stock=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(stock,Items.WATER_BUCKET)>0)return null;
        for(int i=0;i<stock.size();i++){
            var bucket=stock.get(i);
            if(!MunicipalRepairSupply.matches(bucket,Items.BUCKET)||bucket.getCount()>bucket.getMaxStackSize())continue;
            var after=new ArrayList<>(stock);
            after.set(i,bucket.getCount()==1?ItemStack.EMPTY:bucket.copyWithCount(bucket.getCount()-1));
            if(MunicipalRawSupply.insert(after,new ItemStack(Items.WATER_BUCKET)))
                return new Draw(new MunicipalRepairSupply.Input(MunicipalRepairSupply.locker(source),barrel,i,
                        new MunicipalRepairSupply.Required(Items.BUCKET,selected.empty())),selected);
        }
        return null;
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        return collectionPosition(level,state,source)!=null;
    }
    static BlockPos collectionPosition(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var draw=prepare(level,state,source);return draw==null?null:draw.water().approach();
    }

    // Retain the original component entry point for existing native tests.
    static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var position=collectionPosition(level,state,source);
        return position!=null&&collect(level,state,source,position);
    }
    /** Production supplies the exact attended point from the existing raw
     * work task. Reselecting rain versus pump cannot bypass worker attendance. */
    static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,BlockPos attended){
        if(!level.getServer().isSameThread()||!WRITING.add(level))return false;
        try{
            var draw=prepare(level,state,source);if(draw==null||!draw.water().approach().equals(attended))return false;
            var input=draw.input();var selected=draw.water();var pos=selected.cell();
            boolean done=MunicipalRepairSupply.consumeForWrite(level,input,new ItemStack(Items.WATER_BUCKET),()->
                    readyStock(level,state,source)==input.barrel()&&selected.equals(water(level,source))
                    &&level.getBlockState(pos).equals(selected.original())
                    &&level.setBlock(pos,selected.empty(),3)&&level.getBlockState(pos).equals(selected.empty()));
            if(done){state.changed();SocietyServices.changed(level.getServer());}
            return done;
        }finally{WRITING.remove(level);}
    }
}
