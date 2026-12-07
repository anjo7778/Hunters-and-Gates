package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalRainCollector;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Demand-only upstream collection. Ordinary native precipitation (or actual
 * external filling) supplies a real cauldron; neither time nor a quote grants water.
 * The repair crew and original supplier inventory remain the only work/custody owners. */
final class MunicipalRainSupply {
    static final String WATER="minecraft:water_bucket",BUCKET="minecraft:bucket";
    private static final Set<ServerLevel> WRITING=Collections.newSetFromMap(new WeakHashMap<>());
    private MunicipalRainSupply(){}

    private static BarrelBlockEntity ready(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||source==null||!source.municipalRainSupplier())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||plan.repairSupplier().filter(source::equals).isEmpty())return null;
        var p=MunicipalRainCollector.position(source);
        if(!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p)
                ||TrainingService.blocksAt(level,p)||com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                ||level.getBlockEntity(p)!=null||MunicipalWaterFixtures.waterLevel(level.getBlockState(p))!=3)return null;
        return MunicipalRepairSupply.storage(level,state,source);
    }

    /** Native recipe/ore procurement should make a bucket only for a real
     * full tank when finished water and ordinary empty buckets are absent. */
    static boolean needsBucket(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=ready(level,state,source);
        if(barrel==null)return false;
        var stock=MunicipalRawSupply.snapshot(barrel);
        return MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0&&MunicipalRawSupply.count(stock,Items.BUCKET)==0;
    }
    private static MunicipalRepairSupply.Input prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=ready(level,state,source);if(barrel==null)return null;
        var stock=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(stock,Items.WATER_BUCKET)>0)return null;
        for(int i=0;i<stock.size();i++){
            var bucket=stock.get(i);
            if(!MunicipalRepairSupply.matches(bucket,Items.BUCKET)||bucket.getCount()>bucket.getMaxStackSize())continue;
            var after=new ArrayList<>(stock);
            after.set(i,bucket.getCount()==1?ItemStack.EMPTY:bucket.copyWithCount(bucket.getCount()-1));
            if(MunicipalRawSupply.insert(after,new ItemStack(Items.WATER_BUCKET)))
                return new MunicipalRepairSupply.Input(MunicipalRepairSupply.locker(source),barrel,i,
                        new MunicipalRepairSupply.Required(Items.BUCKET,Blocks.CAULDRON.defaultBlockState()));
        }
        return null;
    }
    static boolean available(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        return prepare(level,state,source)!=null;
    }

    /** Called only by the existing assigned and physically attending raw-work
     * path. A successful full-to-empty native write exchanges one real empty
     * bucket for one real water bucket. No fee or new inventory is introduced. */
    static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||!WRITING.add(level))return false;
        try{
            var input=prepare(level,state,source);if(input==null)return false;
            var pos=MunicipalRainCollector.position(source);
            var original=level.getBlockState(pos);
            var empty=Blocks.CAULDRON.defaultBlockState();
            boolean done=MunicipalRepairSupply.consumeForWrite(level,input,new ItemStack(Items.WATER_BUCKET),()->
                    ready(level,state,source)==input.barrel()&&level.getBlockState(pos).equals(original)
                    &&level.setBlock(pos,empty,3)&&level.getBlockState(pos).equals(empty));
            if(done){state.changed();SocietyServices.changed(level.getServer());}
            return done;
        }finally{WRITING.remove(level);}
    }
}
