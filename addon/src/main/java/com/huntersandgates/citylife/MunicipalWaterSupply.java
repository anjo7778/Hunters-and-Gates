package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterReservoir;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One actual full reservoir and one plain empty bucket supply the original
 * repair courier. No second account, new stock counter or remote production. */
final class MunicipalWaterSupply {
    private MunicipalWaterSupply(){}
    private static boolean observed(ServerLevel level,BlockPos pos,BlockState expected){
        return level.hasChunkAt(pos)&&level.getBlockEntity(pos)==null&&level.getBlockState(pos).equals(expected);
    }
    private static boolean full(ServerLevel level,BlockPos pos){
        return level.hasChunkAt(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&!TrainingService.blocksAt(level,pos)
                &&!com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)
                &&level.getBlockEntity(pos)==null&&MunicipalWaterFixtures.waterLevel(level.getBlockState(pos))==3;
    }
    private static BarrelBlockEntity storage(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(source==null||!source.municipalWaterSupplier()||!level.getServer().isSameThread())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return MunicipalPowerService.bound(state,plan)&&plan.repairSupplier(source.site()).filter(source::equals).isPresent()
                ?MunicipalRepairSupply.storage(level,state,source):null;
    }
    static boolean hasWater(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        return storage(level,state,source)!=null&&MunicipalWaterReservoir.cells(source).stream().anyMatch(p->full(level,p));
    }
    private static int bucketSlot(BarrelBlockEntity barrel){
        var stock=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(stock,Items.WATER_BUCKET)>0)return -1;
        for(int i=0;i<stock.size();i++){
            var bucket=stock.get(i);
            if(!MunicipalRepairSupply.matches(bucket,Items.BUCKET)||bucket.getCount()>bucket.getMaxStackSize())continue;
            var after=new ArrayList<>(stock);
            after.set(i,bucket.getCount()==1?ItemStack.EMPTY:bucket.copyWithCount(bucket.getCount()-1));
            if(MunicipalRawSupply.insert(after,new ItemStack(Items.WATER_BUCKET)))return i;
        }
        return -1;
    }
    /** One original water demand can obtain its first container from the
     * existing native recipe/raw-stock owners. A returned or carried bucket
     * takes priority; no new container is made merely because time passed. */
    static boolean bucketNeeded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=storage(level,state,source);
        if(barrel==null||!hasWater(level,state,source)||MunicipalBucketReturn.returning(level,state,source))return false;
        var stock=MunicipalRawSupply.snapshot(barrel);
        return MunicipalRawSupply.count(stock,Items.BUCKET)==0&&MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0;
    }
    static BlockPos task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(!"minecraft:water_bucket".equals(item))return null;
        var barrel=storage(level,state,source);
        if(barrel==null)return null;
        if(bucketSlot(barrel)<0)return bucketNeeded(level,state,source)
                &&MunicipalRepairProduction.available(level,state,source,"minecraft:bucket")?MunicipalRepairProduction.bench(source):null;
        return MunicipalWaterReservoir.cells(source).stream().filter(p->full(level,p)).findFirst().orElse(null);
    }
    static boolean collect(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||demand==null||source==null
                ||!source.municipalWaterSupplier()||worker==null)return false;
        var job=demand.job();var company=state.business(source.id());
        if(job.work!=RepairWork.WATER_REFILL||job.repairCargo!=null||!demand.equals(CityRepairProcurement.destination(level,state,job))
                ||!source.site().equals(demand.facility().site())||!CityRepairProcurement.needsWork(level,demand)
                ||CityRepairProcurement.alreadySupplied(level,state,demand)
                ||MunicipalRepairSupply.storage(level,state,demand.facility())==null
                ||!MunicipalRepairSelection.ready(level,demand.facility(),job)
                ||!CityRepairProcurement.payable(state,demand.facility(),company,demand.item())
                ||!worker.id.equals(job.repairWorker)||state.civilian(worker.id)!=worker
                ||worker.job!=Job.ENGINEER||worker.health<16||worker.recoveryUntil>=0
                ||worker.trip!=null||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING
                ||!source.id().equals(worker.location)||!source.id().equals(worker.workplace)
                ||company==null||!company.employees.contains(worker.id)||!CityRepairCrew.incidentFree(state,worker)
                ||CityRepairProcurement.carriedJob(state,worker)!=null)return false;
        if(bucketNeeded(level,state,source))
            return MunicipalRepairProduction.produceWaterContainer(level,state,demand,source,worker);
        var pos=task(level,state,source,demand.item());var barrel=storage(level,state,source);
        if(pos==null||barrel==null||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,pos))return false;
        int slot=bucketSlot(barrel);if(slot<0)return false;
        var original=level.getBlockState(pos);var dry=Blocks.CAULDRON.defaultBlockState();
        var input=new MunicipalRepairSupply.Input(MunicipalRepairSupply.locker(source),barrel,slot,
                new MunicipalRepairSupply.Required(Items.BUCKET,dry));
        boolean[] attempted={false};
        state.reconstructionCommit=true;
        try{
            return MunicipalRepairSupply.exchangeForWrite(level,input,new ItemStack(Items.WATER_BUCKET),()->{
                    if(storage(level,state,source)!=barrel||!full(level,pos)||!observed(level,pos,original))return false;
                    attempted[0]=true;
                    return level.setBlock(pos,dry,3)&&observed(level,pos,dry);
                },()->!attempted[0]||observed(level,pos,original),()->attempted[0]&&observed(level,pos,dry));
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }
}
