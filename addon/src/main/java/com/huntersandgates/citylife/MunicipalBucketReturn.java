package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;

/** A completed water refill may return one real empty bucket through the
 * existing repair worker and cargo owner. Before pickup the bucket remains
 * in the civic barrel; after pickup the existing cargo holds it exactly once. */
final class MunicipalBucketReturn {
    private MunicipalBucketReturn(){}
    private record Endpoints(InfrastructurePlan.Facility source,InfrastructurePlan.Facility civic){}
    private static Endpoints endpoints(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!level.getServer().isSameThread()||job==null||worker==null||state.repairs.get(job.id)!=job
                ||state.civilian(worker.id)!=worker||!worker.id.equals(job.repairWorker)||worker.health<=0
                ||job.work!=RepairWork.WATER_REFILL||job.restored!=1||job.repairCargo!=null
                ||worker.job!=Job.ENGINEER||CityRepairProcurement.carriedJob(state,worker)!=null
                ||CityDevelopment.assigned(state,worker))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var civic=plan.facility(job.facility).orElse(null);
        var source=civic==null?null:plan.repairSupplierAt(civic.site()).filter(InfrastructurePlan.Facility::municipalWaterSupplier).orElse(null);
        if(source==null||civic==null||civic.kind()!=FacilityKind.GOVERNMENT||!(civic.municipalStructuralRepairPilot()||civic.municipalOperatingUtilities())
                ||!source.site().equals(civic.site())||!source.id().equals(worker.workplace))return null;
        var point=job.blocks.getFirst().position();
        if(!MunicipalWaterMaintenance.required(civic,new BlockPos(point.x(),point.y(),point.z())))return null;
        var company=state.business(source.id());var a=state.property(source.id());var b=state.property(civic.id());
        if(company==null||company.job!=Job.ENGINEER||!company.employees.contains(worker.id)
                ||a==null||b==null||!a.kind.equals("WORKSHOP")||!b.kind.equals("GOVERNMENT")
                ||a.country!=source.countryId()||b.country!=civic.countryId()||a.city!=source.cityId()||b.city!=civic.cityId()
                ||!a.owner.equals(Owner.publicOwner(a.country))||!b.owner.equals(Owner.publicOwner(b.country)))return null;
        return new Endpoints(source,civic);
    }
    private static boolean availableWorker(CityLifeState state,Civilian worker){
        return worker.health>=16&&worker.recoveryUntil<0&&CityRepairCrew.incidentFree(state,worker)
                &&worker.routine!=Routine.EVACUATING&&worker.routine!=Routine.SHELTERED&&worker.routine!=Routine.RESPONDING;
    }
    private static boolean open(ServerLevel level,CityLifeState state,Endpoints endpoints){
        var a=state.property(endpoints.source.id());var b=state.property(endpoints.civic.id());
        return !a.locked&&!b.locked&&a.renter==null&&b.renter==null
                &&InfrastructureServer.isReady(level,endpoints.source.id())&&InfrastructureServer.isReady(level,endpoints.civic.id());
    }
    /** Called only after actual successful paid refill, before its original
     * completion releases the attending worker. Never create an item here. */
    static void schedule(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility civic){
        var endpoints=endpoints(level,state,job,worker);
        if(endpoints!=null&&endpoints.civic.equals(civic)&&open(level,state,endpoints)
                &&CityRepairProcurement.slot(MunicipalRepairSupply.storage(level,state,civic),Items.BUCKET)>=0)
            job.bucketReturn=true;
    }
    /** Lost employment or incompatible ownership cancels only uncollected
     * duty. The actual bucket is still in its original native inventory. */
    static void releaseInvalid(ServerLevel level,CityLifeState state,RepairJob job){
        // This cleanup runs inside the original guarded reconstruction pass.
        if(!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null)))return;
        if(job.bucketReturnPending()&&endpoints(level,state,job,state.civilian(job.repairWorker))==null)
            CityRepairCrew.release(level,state,job);
    }
    static CityRepairProcurement.Approach approach(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        var e=endpoints(level,state,job,worker);
        if(e==null||!job.completedWaterRefill()||!job.bucketReturnPending()||!availableWorker(state,worker)||!open(level,state,e)
                ||!CityRepairProcurement.settledAt(worker,e.civic))return null;
        return new CityRepairProcurement.Approach(e.civic,MunicipalRepairSupply.locker(e.civic));
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit||!job.bucketReturnPending()||!job.completedWaterRefill()||job.writing
                ||!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null)))return false;
        var e=endpoints(level,state,job,worker);
        if(e==null){CityRepairCrew.release(level,state,job);return false;}
        if(!availableWorker(state,worker)||!open(level,state,e))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(CityRepairProcurement.settledAt(worker,e.civic)){
            worker.routine=Routine.WORKING;
            if(!CityRepairProcurement.atLocker(level,worker,e.civic))return true;
            var barrel=MunicipalRepairSupply.storage(level,state,e.civic);
            if(barrel==null)return true;
            int slot=CityRepairProcurement.slot(barrel,Items.BUCKET);
            if(slot<0){CityRepairCrew.release(level,state,job);return false;}
            var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<>(before);
            var held=before.get(slot);
            if(held.getCount()>held.getMaxStackSize()||!MunicipalRepairSupply.matches(held,Items.BUCKET))return true;
            after.set(slot,held.getCount()==1?net.minecraft.world.item.ItemStack.EMPTY:held.copyWithCount(held.getCount()-1));
            var cargo=new RepairCargo(e.source.id(),worker.id,"minecraft:bucket",0);
            job.writing=true;state.reconstructionCommit=true;
            try{
                if(MunicipalRepairSupply.storage(level,state,e.civic)!=barrel||!MunicipalRawSupply.unchanged(barrel,before))return true;
                MunicipalRawSupply.commit(barrel,before,after);
                job.repairCargo=cargo;
                CityRepairCrew.release(level,state,job);
                state.changed();SocietyServices.changed(level.getServer());
            }finally{job.writing=false;state.reconstructionCommit=false;}
            // Existing recoveryDuty will return the exact cargo to the
            // workshop using ordinary transport and original locker attendance.
            return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,e.civic.id());}
        return true;
    }
}
