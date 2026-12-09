package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** The completed refill retains one container-return receipt on its original
 * repair job. The native barrel, existing cargo, engineer and trip own every
 * actual movement; the receipt is never an item or a second paid work order. */
final class MunicipalBucketReturn {
    private MunicipalBucketReturn(){}

    static boolean pending(RepairJob job){
        return job!=null&&job.bucketReturn&&job.work==RepairWork.WATER_REFILL&&job.complete();
    }

    private static InfrastructurePlan.Facility worksite(ServerLevel level,CityLifeState state,RepairJob job){
        if(!pending(job)||state.repairs.get(job.id)!=job)return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var site=plan.facility(job.facility).orElse(null);var property=state.property(job.facility);
        var p=job.blocks.getFirst().position();
        return site!=null&&MunicipalWaterMaintenance.required(site,new net.minecraft.core.BlockPos(p.x(),p.y(),p.z()))
                &&property!=null&&property.owner.equals(Owner.publicOwner(site.countryId()))
                &&property.country==site.countryId()&&property.city==site.cityId()
                &&property.kind.equals(site.kind().name())&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,site.id())?site:null;
    }

    private static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,RepairJob job){
        var site=worksite(level,state,job);var source=CityRepairProcurement.supplier(level,state,job==null?null:job.facility);
        if(site==null||source==null||!source.site().equals(site.site())||source.id().equals(site.id()))return null;
        var property=state.property(source.id());
        return property!=null&&property.owner.equals(Owner.publicOwner(source.countryId()))
                &&property.country==source.countryId()&&property.city==source.cityId()
                &&property.kind.equals(source.kind().name())&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,source.id())?source:null;
    }

    /** Completion logistics do not require another labor fee or supplier cash
     * headroom. Ordinary crew eligibility still applies at the original caller. */
    static boolean valid(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Business company){
        var source=supplier(level,state,job);
        return source!=null&&company!=null&&company.facility.equals(source.id())
                &&worker!=null&&worker.id.equals(job.repairWorker)&&source.id().equals(worker.workplace)
                &&(job.repairCargo==null||job.repairCargo.item().equals("minecraft:bucket")
                    &&job.repairCargo.cursor()==0&&job.repairCargo.supplier().equals(source.id())
                    &&job.repairCargo.carrier().equals(worker.id))
                &&(worker.trip==null||job.facility.equals(worker.destination)||source.id().equals(worker.destination));
    }

    private static int slot(BarrelBlockEntity barrel){
        if(barrel==null||barrel.isRemoved())return -1;
        for(int i=0;i<barrel.getContainerSize();i++){
            var item=barrel.getItem(i);
            if(MunicipalRepairSupply.matches(item,Items.BUCKET)&&item.getCount()<=item.getMaxStackSize())return i;
        }
        return -1;
    }

    /** The existing bounded reconstruction pass may reserve a returner. A
     * disappeared/unloaded bucket is never reconstructed from this receipt. */
    static void reserve(ServerLevel level,CityLifeState state,RepairJob job){
        if(!pending(job)||!level.getServer().isSameThread())return;
        var site=worksite(level,state,job);var source=supplier(level,state,job);
        if(site==null||source==null){CityRepairCrew.release(level,state,job);return;}
        if(job.repairCargo!=null)return; // Its original carrier owns recovery.
        var barrel=MunicipalRepairSupply.storage(level,state,site);
        if(barrel==null){
            // A valid assigned trip can outlive the source chunk's loaded
            // window; stock is rechecked only at actual pickup.
            if(job.repairWorker==null)return;
        }else if(slot(barrel)<0){CityRepairCrew.release(level,state,job);return;}
        CityRepairCrew.reserveWorker(level,state,job,state.property(site.id()),state.business(source.id()));
    }

    /** The existing civilian cursor calls this before its ordinary work/home
     * routine. Labor still releases on completion, but an on-site eligible
     * engineer need not depart empty-handed before claiming the real return. */
    static RepairJob reserveAtWorksite(ServerLevel level,CityLifeState state,Civilian worker){
        if(state.reconstructionCommit||worker.job!=Job.ENGINEER||worker.trip!=null||!worker.destination.isEmpty()
                ||worker.routine!=Routine.WORKING||CityRepairProcurement.carriedJob(state,worker)!=null)return null;
        for(var job:state.repairs.values()){
            if(!pending(job)||job.repairWorker!=null||job.repairCargo!=null||!job.facility.equals(worker.location))continue;
            var source=supplier(level,state,job);
            if(source==null||!source.id().equals(worker.workplace))continue;
            reserve(level,state,job);
            if(worker.id.equals(job.repairWorker))return job;
        }
        return null;
    }

    private static boolean settled(Civilian worker,InfrastructurePlan.Facility facility){
        return worker.trip==null&&worker.destination.isEmpty()&&facility.id().equals(worker.location);
    }

    private static boolean pickup(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,
                                  InfrastructurePlan.Facility site,InfrastructurePlan.Facility source){
        if(state.reconstructionCommit||job.repairCargo!=null||CityRepairProcurement.carriedJob(state,worker)!=null
                ||!valid(level,state,job,worker,state.business(source.id()))||!settled(worker,site)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),site,MunicipalRepairSupply.locker(site)))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,site);int slot=slot(barrel);
        if(slot<0)return false;
        var before=MunicipalRawSupply.snapshot(barrel);
        var cargo=new RepairCargo(source.id(),worker.id,"minecraft:bucket",0);
        state.reconstructionCommit=true;
        try{
            if(MunicipalRepairSupply.storage(level,state,site)!=barrel||!MunicipalRawSupply.unchanged(barrel,before))return false;
            // Mutate the actual plain stack and its custody together before
            // setChanged can notify a neighboring native block. No receipt
            // points to an item still present in this source slot.
            barrel.getItem(slot).shrink(1);
            job.repairCargo=cargo;
            state.changed();SocietyServices.changed(level.getServer());barrel.setChanged();return true;
        }finally{state.reconstructionCommit=false;}
    }

    static boolean deposit(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,
                           InfrastructurePlan.Facility source){
        var cargo=job.repairCargo;
        if(state.reconstructionCommit||!pending(job)||cargo==null||!cargo.item().equals("minecraft:bucket")
                ||!cargo.carrier().equals(worker.id)||!cargo.supplier().equals(source.id())||!settled(worker,source)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,MunicipalRepairSupply.locker(source)))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return false;
        int destination=-1;boolean merge=false;
        for(int i=0;i<barrel.getContainerSize();i++){
            var item=barrel.getItem(i);
            if(MunicipalRepairSupply.matches(item,Items.BUCKET)&&item.getCount()<item.getMaxStackSize()){
                destination=i;merge=true;break;
            }
            if(destination<0&&item.isEmpty())destination=i;
        }
        if(destination<0)return false;
        state.reconstructionCommit=true;
        boolean installed=false;
        try{
            // The native Barrel implementation installs setItem's stack
            // before its comparator notification. All slots have already
            // unpacked their loot table during preflight. Once installation
            // begins, callbacks may move that native item but cannot create
            // another held copy by throwing from its notification.
            if(merge){barrel.getItem(destination).grow(1);installed=true;barrel.setChanged();}
            else{installed=true;barrel.setItem(destination,new ItemStack(Items.BUCKET));}
            return true;
        }finally{
            try{
                if(installed){
                    job.repairCargo=null;job.bucketReturn=false;
                    CityRepairCrew.release(level,state,job);worker.lastRoutineSlot=-1;
                    state.changed();SocietyServices.changed(level.getServer());
                }
            }finally{state.reconstructionCommit=false;}
        }
    }

    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!pending(job))return false;
        if(state.reconstructionCommit)return true;
        if(job.repairCargo!=null)return CityRepairProcurement.recoveryDuty(level,state,worker);
        var site=worksite(level,state,job);var source=supplier(level,state,job);
        if(site==null||source==null)return true;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settled(worker,site)){
            worker.routine=Routine.WORKING;pickup(level,state,job,worker,site,source);return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,site.id());}
        return true;
    }

    static CityRepairProcurement.Approach approach(ServerLevel level,CityLifeState state,Civilian worker,RepairJob job){
        if(!pending(job)||job.repairCargo!=null)return null;
        var site=worksite(level,state,job);
        return site!=null&&settled(worker,site)?new CityRepairProcurement.Approach(site,MunicipalRepairSupply.locker(site)):null;
    }

    /** A real bucket already returning is supply in transit, not permission
     * to purchase or manufacture another container for that same demand. */
    static boolean returning(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(source==null)return false;
        for(var job:state.repairs.values())if(pending(job)){
            var original=supplier(level,state,job);
            if(original==null||!original.id().equals(source.id()))continue;
            if(job.repairCargo!=null)return true;
            var site=worksite(level,state,job);
            if(site!=null&&slot(MunicipalRepairSupply.storage(level,state,site))>=0)return true;
        }
        return false;
    }

    static String status(ServerLevel level,CityLifeState state,RepairJob job){
        if(job.repairCargo!=null)return "Refill container held by its original carrier; physical return to the original workshop is pending. No additional fee is due.";
        var site=worksite(level,state,job);
        if(site==null)return "Refill complete; original public worksite unavailable for its pending empty-bucket return.";
        var barrel=MunicipalRepairSupply.storage(level,state,site);
        if(barrel==null)return "Refill complete; empty-bucket return waits for the original loaded worksite barrel.";
        return slot(barrel)<0?"Refill complete; the actual empty bucket is absent from the worksite barrel. Return remains held; no replacement is created.":
                "Refill complete; one actual empty bucket awaits the engineer at the worksite barrel for return to the original workshop.";
    }
}
