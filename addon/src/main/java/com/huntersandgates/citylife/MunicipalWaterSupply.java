package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalRainCollector;
import com.huntersandgates.city.infrastructure.MunicipalReserveIntake;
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

/** One collection owner for the saved reservoir, rain and powered-reserve
 * layouts. Actual water and a plain bucket enter the original supplier stock;
 * the existing repair job, worker, courier and accounts remain authoritative. */
final class MunicipalWaterSupply {
    static final String WATER="minecraft:water_bucket",BUCKET="minecraft:bucket";
    private record Water(BlockPos approach,BlockPos cell,BlockState original,BlockState empty){}
    private record Draw(MunicipalRepairSupply.Input input,Water water){}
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
        return MunicipalPowerService.bound(state,plan)&&plan.repairSupplierAt(source.site()).filter(source::equals).isPresent()
                ?MunicipalRepairSupply.storage(level,state,source):null;
    }
    /** Prefer the actual full rain collector. Frozen two-cauldron suppliers
     * keep their own original cells, and reserve layouts require the real
     * powered intake and sealed source. No missing source is reconstructed. */
    private static Water water(ServerLevel level,InfrastructurePlan.Facility source){
        if(source.municipalRainSupplier()){
            var rain=MunicipalRainCollector.position(source);
            if(full(level,rain))return new Water(rain,rain,level.getBlockState(rain),Blocks.CAULDRON.defaultBlockState());
        }
        for(var cell:MunicipalWaterReservoir.cells(source))
            if(full(level,cell))return new Water(cell,cell,level.getBlockState(cell),Blocks.CAULDRON.defaultBlockState());
        var reserve=MunicipalReserveWater.availableCell(level,source);
        return reserve==null?null:new Water(MunicipalReserveIntake.pump(source),reserve,
                level.getBlockState(reserve),Blocks.AIR.defaultBlockState());
    }
    static boolean hasWater(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        return storage(level,state,source)!=null&&water(level,source)!=null;
    }
    /** Native crafting/mining or voluntary intake may provide a bucket only
     * when there is real accessible water and no finished or empty stock. */
    static boolean needsBucket(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=storage(level,state,source);
        if(barrel==null||water(level,source)==null)return false;
        var stock=MunicipalRawSupply.snapshot(barrel);
        return MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0&&MunicipalRawSupply.count(stock,Items.BUCKET)==0;
    }
    private static Draw prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var barrel=storage(level,state,source);if(barrel==null)return null;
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
    static BlockPos task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(!WATER.equals(item))return null;
        var draw=prepare(level,state,source);return draw==null?null:draw.water().approach();
    }
    /** The same live funded refill authorizes bucket production and collection.
     * A stale assignment cannot keep consuming upstream materials after its
     * destination, custody, employer or municipal funding has changed. */
    static boolean requested(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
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
        return storage(level,state,source)!=null;
    }
    static boolean collect(ServerLevel level,CityLifeState state,CityRepairProcurement.Destination demand,
                           InfrastructurePlan.Facility source,Civilian worker){
        if(!requested(level,state,demand,source,worker))return false;
        var attended=task(level,state,source,demand.item());
        if(attended==null||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,attended))return false;
        return collectAt(level,state,source,attended);
    }
    /** Shared native transaction, also exercised directly by component tests.
     * Production reaches it only through the full demand/attendance entry.
     * Re-selecting rain versus pump cannot change the point the worker attended. */
    static boolean collectAt(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,BlockPos attended){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||attended==null)return false;
        var draw=prepare(level,state,source);
        if(draw==null||!draw.water().approach().equals(attended))return false;
        var input=draw.input();var selected=draw.water();var pos=selected.cell();
        boolean[] attempted={false};
        state.reconstructionCommit=true;
        try{
            return MunicipalRepairSupply.exchangeForWrite(level,input,new ItemStack(Items.WATER_BUCKET),()->{
                    if(storage(level,state,source)!=input.barrel()||!selected.equals(water(level,source))
                            ||!observed(level,pos,selected.original()))return false;
                    attempted[0]=true;
                    return level.setBlock(pos,selected.empty(),3)&&observed(level,pos,selected.empty());
                },()->!attempted[0]||observed(level,pos,selected.original()),
                ()->attempted[0]&&observed(level,pos,selected.empty()));
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }
}
