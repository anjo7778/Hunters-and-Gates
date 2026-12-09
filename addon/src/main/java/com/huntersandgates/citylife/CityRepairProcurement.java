package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One repair-specific hand-carried material. The original repair job retains
 * custody while the existing civilian trip carries its worker. No generalized
 * freight mode, new wallet, automatic stock creation or upstream producer. */
final class CityRepairProcurement {
    private CityRepairProcurement(){}
    record Destination(RepairJob job,InfrastructurePlan.Facility facility,int index,BlockPos position,
                       MunicipalRepairSupply.Required required,String item){}
    static RepairJob carriedJob(CityLifeState state,Civilian worker){
        for(var job:state.repairs.values())if(job.repairCargo!=null&&job.repairCargo.carrier().equals(worker.id))return job;
        return null;
    }
    static boolean hasConstructionWork(CityLifeState state,RepairJob job){
        return job!=null&&state.constructionWorks.values().stream().anyMatch(w->job.id.equals(w.repairJob));
    }
    /** Existing source custody must retire even when another actor restores
     * the destination or its original deed changes. This does not admit a
     * new production batch or authorize work on that changed destination. */
    static Destination recoveryDestination(ServerLevel level,CityLifeState state,RepairJob job){
        if(job==null||state.repairs.get(job.id)!=job)return null;
        var work=state.constructionWorks.values().stream().filter(w->job.id.equals(w.repairJob)).findFirst().orElse(null);
        var source=supplier(level,state,job);var f=InfrastructureServer.facility(level,job.facility).orElse(null);
        if(work==null||source==null||f==null||!source.id().equals(work.supplier)||!job.facility.equals(work.target)
                ||work.openedCycle!=job.observedCycle||work.workIndex<0||work.workIndex>=job.blocks.size())return null;
        var record=job.blocks.get(work.workIndex);var p=record.position();var position=new BlockPos(p.x(),p.y(),p.z());
        var original=CityReconstruction.restore(record);var required=CityOriginalRepair.managed(job)?CityOriginalRepair.required(original)
                :MunicipalRepairSupply.requiredItem(f,position,original);
        if(required==null||!BuiltInRegistries.ITEM.getKey(required.item()).toString().equals(work.product))return null;
        return new Destination(job,f,work.workIndex,position,required,work.product);
    }
    static boolean concreteDuty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!hasConstructionWork(state,job))return false;
        var d=recoveryDestination(level,state,job);var source=supplier(level,state,job);
        if(d==null||source==null||!source.id().equals(worker.workplace)||!worker.id.equals(job.repairWorker))return true;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settledAt(worker,source)){
            worker.routine=Routine.WORKING;MunicipalRawSupply.work(level,state,d,source,worker);return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    static Approach concreteApproach(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        var d=recoveryDestination(level,state,job);var source=supplier(level,state,job);
        if(d==null||source==null||!settledAt(worker,source))return null;
        var task=MunicipalConcreteSupply.recovery(level,state,source,job);
        return task==null?null:new Approach(source,task.position());
    }
    static Destination destination(ServerLevel level,CityLifeState state,RepairJob job){
        if(job==null||job.writing||job.complete()||state.repairs.get(job.id)!=job)return null;
        if(CityOriginalRepair.managed(job)){
            if(!CityOriginalRepair.authorized(level,state,job)||job.repairPayment!=null)return null;
            var target=CityOriginalRepair.at(level,state,job);
            if(target==null||!CityOriginalRepair.needed(level,target))return null;
            String item=BuiltInRegistries.ITEM.getKey(target.required().item()).toString();
            return new Destination(job,target.facility(),job.cursor,target.position(),target.required(),item);
        }
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var f=plan.facility(job.facility).orElse(null);
        if(f==null||!f.municipalProcurementPilot()||!InfrastructureServer.isReady(level,f.id()))return null;
        if(job.supportState()&&!f.municipalStructuralRepairPilot()||job.paidAhead.contains(job.workIndex())
                ||!MunicipalRepairSelection.pending(level,f,job))return null;
        var property=state.property(f.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(f.countryId()))||property.locked||property.renter!=null)return null;
        int index=job.workIndex();var original=job.blocks.get(index);var p=original.position();
        var position=new BlockPos(p.x(),p.y(),p.z());
        var block=CityReconstruction.restore(original);
        var required=job.work==RepairWork.WATER_REFILL
                ?MunicipalWaterMaintenance.required(f,position)?new MunicipalRepairSupply.Required(Items.WATER_BUCKET,MunicipalWaterMaintenance.filled()):null
                :block==null?null:MunicipalRepairSupply.requiredItem(f,position,block);
        if(required==null)return null;
        if(job.work==RepairWork.RESTORE_BLOCK&&f.municipalStructuralRepairPilot()){
            var unit=MunicipalRepairUnit.resolve(f,position,required.replacement());
            // An incompatible partial unit is an inspection hold, not a new
            // material demand. Existing unpaid cargo takes the return path.
            if(unit==null||level.hasChunkAt(position)&&!MunicipalRepairUnit.needsWork(level,unit))return null;
        }
        String item=BuiltInRegistries.ITEM.getKey(required.item()).toString();
        if(!item.equals(job.work==RepairWork.WATER_REFILL?"minecraft:water_bucket":RepairMaterialPolicy.itemFor(original.block())))return null;
        return new Destination(job,f,index,position,required,item);
    }
    /** Resolve the original supplier from the worksite's saved cohort. A
     * second city's job must never select the first city's workshop. */
    static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,String facility){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||facility==null)return null;
        var target=plan.facility(facility).orElse(null);
        return target==null?null:plan.repairSupplier(target.site()).orElse(null);
    }
    static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,RepairJob job){
        return job==null?null:supplier(level,state,job.facility);
    }
    private static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,RepairCargo cargo){
        if(cargo==null)return null;
        var f=supplier(level,state,cargo.supplier());
        return f!=null&&f.id().equals(cargo.supplier())?f:null;
    }
    private static int slot(net.minecraft.world.level.block.entity.BarrelBlockEntity barrel,Item item){
        if(barrel==null)return -1;
        for(int i=0;i<barrel.getContainerSize();i++)if(MunicipalRepairSupply.matches(barrel.getItem(i),item))return i;
        return -1;
    }
    static boolean payable(CityLifeState state,InfrastructurePlan.Facility f,Business company,String item){
        return company!=null&&company.country==f.countryId()
                &&RepairMaterialPolicy.canPay(state.publicBalance(f.countryId()),company.cash,company.totalSales,item);
    }
    static boolean payable(CityLifeState state,Destination demand,Business company){
        return demand!=null&&(CityOriginalRepair.managed(demand.job())
                ?CityPropertyRepairFunding.payable(state,demand.job(),company,demand.item())
                :payable(state,demand.facility(),company,demand.item()));
    }
    static boolean alreadySupplied(ServerLevel level,CityLifeState state,Destination d){
        return missingSupply(level,state,d)==0;
    }
    static int missingSupply(ServerLevel level,CityLifeState state,Destination d){
        if(CityOriginalRepair.managed(d.job()))return 1;
        var stock=MunicipalRepairSupply.storage(level,state,d.facility());
        int available=stock==null?0:MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),d.required().item());
        return Math.max(0,d.required().count()-available);
    }
    static boolean request(ServerLevel level,CityLifeState state,RepairJob job){
        if(job.repairCargo!=null)return true;
        var d=destination(level,state,job);var source=supplier(level,state,job);
        if(d==null||source==null||!source.site().equals(d.facility().site())||!MunicipalRepairSelection.ready(level,d.facility(),job)
                ||!CityOriginalRepair.managed(job)&&MunicipalRepairSupply.storage(level,state,d.facility())==null
                ||alreadySupplied(level,state,d))return false;
        var company=state.business(source.id());var property=state.property(source.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(source.countryId()))||property.locked||property.renter!=null
                ||!InfrastructureServer.isReady(level,source.id())||!payable(state,d,company))return false;
        if(job.repairWorker!=null){
            var worker=state.civilian(job.repairWorker);
            if(worker==null||!source.id().equals(worker.workplace))CityRepairCrew.release(level,state,job);
        }
        // A returning assigned engineer may outlive the source chunk's loaded
        // window. New collections require actual observed stock; an existing
        // reservation waits for a loaded recheck without claiming any item.
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())<0
                &&!MunicipalRepairProduction.available(level,state,source,d.item())
                &&MunicipalWaterSupply.task(level,state,source,d.item())==null
                &&MunicipalRawSupply.task(level,state,source,d)==null
                &&(job.repairWorker==null||level.hasChunkAt(MunicipalRepairSupply.locker(source))
                    &&level.hasChunkAt(MunicipalRepairProduction.bench(source))))return false;
        return CityRepairCrew.reserveWorker(level,state,job,state.property(job.facility),company)!=null;
    }
    private static boolean settledAt(Civilian worker,InfrastructurePlan.Facility f){
        return worker.trip==null&&worker.destination.isEmpty()&&f.id().equals(worker.location);
    }
    private static boolean atLocker(ServerLevel level,Civilian worker,InfrastructurePlan.Facility f){
        return settledAt(worker,f)&&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),f,MunicipalRepairSupply.locker(f));
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    private static boolean pickup(ServerLevel level,CityLifeState state,Destination d,Civilian worker,InfrastructurePlan.Facility source){
        if(d.job().repairCargo!=null||carriedJob(state,worker)!=null||!worker.id.equals(d.job().repairWorker)
                ||!source.id().equals(worker.workplace)||!atLocker(level,worker,source)||alreadySupplied(level,state,d)
                ||!MunicipalRepairSelection.ready(level,d.facility(),d.job()))return false;
        var company=state.business(source.id());
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        int i=slot(barrel,d.required().item());
        if(i<0||!payable(state,d,company))return false;
        var cargo=new RepairCargo(source.id(),worker.id,d.item(),d.index());
        var actual=barrel.getItem(i);var before=actual.copy();boolean transferred=false;
        state.reconstructionCommit=true;
        try{
            if(MunicipalRepairSupply.storage(level,state,source)!=barrel||barrel.getItem(i)!=actual
                    ||!ItemStack.matches(actual,before)||!MunicipalRepairSupply.matches(actual,d.required().item()))return false;
            // Native notification observes the already-settled one-item
            // custody, including throwing and reentrant container callbacks.
            actual.shrink(1);d.job().repairCargo=cargo;transferred=true;barrel.setChanged();return true;
        }finally{try{if(transferred)changed(level,state);}finally{state.reconstructionCommit=false;}}
    }
    private static ItemStack item(RepairCargo cargo){
        var type=BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item()));
        return type==Items.AIR?ItemStack.EMPTY:new ItemStack(type);
    }
    static boolean needsWork(ServerLevel level,Destination d){
        if(d!=null&&CityOriginalRepair.managed(d.job()))return CityOriginalRepair.needed(level,CityOriginalRepair.at(level,CityLifeService.state(level.getServer()),d.job()));
        return d!=null&&level.hasChunkAt(d.position())&&level.getBlockEntity(d.position())==null
                &&(d.job().work==RepairWork.WATER_REFILL?MunicipalWaterMaintenance.needsWater(level.getBlockState(d.position()))
                    :d.facility().municipalStructuralRepairPilot()?MunicipalRepairUnit.needsWork(level,MunicipalRepairUnit.resolve(d.facility(),d.position(),d.required().replacement()))
                        :level.getBlockState(d.position()).isAir());
    }
    private static boolean stillNeeded(ServerLevel level,Destination d,RepairCargo cargo){
        return d!=null&&d.index()==cargo.cursor()&&d.item().equals(cargo.item())
                &&(!level.hasChunkAt(d.position())||needsWork(level,d));
    }
    private static boolean deliver(ServerLevel level,CityLifeState state,Destination d,Civilian worker){
        var job=d.job();var cargo=job.repairCargo;
        if(cargo==null||!cargo.carrier().equals(worker.id)||!worker.id.equals(job.repairWorker)||!stillNeeded(level,d,cargo)
                ||!level.hasChunkAt(d.position())||!atLocker(level,worker,d.facility()))return false;
        var source=supplier(level,state,cargo);
        if(source==null)return false;
        var property=state.property(source.id());var company=state.business(source.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(source.countryId()))||property.locked||property.renter!=null
                ||!InfrastructureServer.isReady(level,source.id())||!payable(state,d,company))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,d.facility());
        if(!MunicipalRepairSupply.insert(barrel,item(cargo)))return false;
        long price=RepairMaterialPolicy.price(cargo.item());
        state.publicFunds.put(d.facility().countryId(),state.publicBalance(d.facility().countryId())-price);
        company.cash+=price;company.totalSales+=price;job.repairCargo=null;changed(level,state);return true;
    }
    private static boolean returnCargo(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility source){
        var cargo=job.repairCargo;
        if(cargo==null||!cargo.carrier().equals(worker.id)||!source.id().equals(cargo.supplier())||!atLocker(level,worker,source))return false;
        if(MunicipalBucketReturn.pending(job))return MunicipalBucketReturn.deposit(level,state,job,worker,source);
        if(CityOriginalRepair.managed(job))return returnOriginalCargo(level,state,job,worker,source);
        if(!MunicipalRepairSupply.insert(MunicipalRepairSupply.storage(level,state,source),item(cargo)))return false;
        job.repairCargo=null;worker.lastRoutineSlot=-1;changed(level,state);return true;
    }
    private static boolean returnOriginalCargo(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility source){
        var cargo=job.repairCargo;var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(cargo==null||barrel==null||state.reconstructionCommit)return false;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new java.util.ArrayList<>(before);
        if(!MunicipalRepairSupply.matches(item(cargo),BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item())))
                ||!MunicipalRawSupply.insert(after,item(cargo))||!MunicipalRawSupply.unchanged(barrel,before))return false;
        state.reconstructionCommit=true;boolean transferred=false;
        try{
            if(!CityPropertyRepairFunding.refundHeld(state,job)||job.repairCargo!=cargo
                    ||MunicipalRepairSupply.storage(level,state,source)!=barrel||!MunicipalRawSupply.unchanged(barrel,before))return false;
            for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),after.get(i))){
                job.repairCargo=null;transferred=true;barrel.setItem(i,after.get(i).copy());break;
            }
            if(transferred)worker.lastRoutineSlot=-1;return transferred;
        }finally{try{if(transferred)changed(level,state);}finally{state.reconstructionCommit=false;}}
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return true;
        if(MunicipalBucketReturn.pending(job))return MunicipalBucketReturn.duty(level,state,job,worker);
        var d=destination(level,state,job);
        var cargo=job.repairCargo;
        if(cargo!=null){
            if(!cargo.carrier().equals(worker.id)||!stillNeeded(level,d,cargo)||alreadySupplied(level,state,d)){
                CityRepairCrew.release(level,state,job);return recoveryDuty(level,state,worker);
            }
            // If funding disappears, return the unpaid item rather than minting
            // money or claiming that an unaccepted delivery has completed.
            var source=supplier(level,state,cargo);
            if(source==null||!payable(state,d,state.business(source.id()))){
                CityRepairCrew.release(level,state,job);return recoveryDuty(level,state,worker);
            }
            if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
            if(settledAt(worker,d.facility())){
                if(CityOriginalRepair.managed(job)){worker.routine=Routine.WORKING;return false;}
                worker.routine=Routine.WORKING;deliver(level,state,d,worker);return true;
            }
            if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,d.facility().id());}
            return true;
        }
        if(d==null||alreadySupplied(level,state,d))return false;
        if(!MunicipalRepairSelection.ready(level,d.facility(),job))return true;
        var source=supplier(level,state,job);
        if(source==null||!source.id().equals(worker.workplace))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settledAt(worker,source)){
            worker.routine=Routine.WORKING;
            if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)pickup(level,state,d,worker,source);
            else if(!MunicipalWaterSupply.collect(level,state,d,source,worker)
                    &&!MunicipalRepairProduction.produce(level,state,d,source,worker))
                MunicipalRawSupply.work(level,state,d,source,worker);
            return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    /** A superseded job retains its original unpaid cargo until its actual
     * carrier returns it. Emergencies take priority. Deceased or unavailable
     * carriers are retained for a future explicit recovery path. */
    static boolean recoveryDuty(ServerLevel level,CityLifeState state,Civilian worker){
        var job=carriedJob(state,worker);
        if(state.reconstructionCommit)return job!=null;
        if(job==null||worker.health<16||worker.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,worker)
                ||worker.routine==Routine.EVACUATING||worker.routine==Routine.SHELTERED||worker.routine==Routine.RESPONDING)return false;
        if(MunicipalStorageRecovery.reserveCargo(job))return MunicipalStorageRecovery.returnDuty(level,state,job,worker);
        var source=supplier(level,state,job.repairCargo);
        if(source==null||!InfrastructureServer.isReady(level,source.id()))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settledAt(worker,source)){
            worker.routine=Routine.WORKING;returnCargo(level,state,job,worker,source);return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    record Approach(InfrastructurePlan.Facility facility,BlockPos position){}
    static Approach approach(ServerLevel level,CityLifeState state,Civilian worker,RepairJob assigned){
        if(worker.health<16||worker.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,worker)
                ||worker.routine==Routine.EVACUATING||worker.routine==Routine.SHELTERED||worker.routine==Routine.RESPONDING)return null;
        var carried=carriedJob(state,worker);
        if(carried!=null){
            if(MunicipalStorageRecovery.reserveCargo(carried))return MunicipalStorageRecovery.approach(level,state,worker,carried,assigned==carried);
            var cargo=carried.repairCargo;var d=destination(level,state,carried);
            var f=assigned==carried&&stillNeeded(level,d,cargo)&&!alreadySupplied(level,state,d)?d.facility():supplier(level,state,cargo);
            return f!=null&&settledAt(worker,f)?new Approach(f,MunicipalRepairSupply.locker(f)):null;
        }
        if(MunicipalStorageRecovery.claim(assigned))return MunicipalStorageRecovery.approach(level,state,worker,assigned,true);
        var returning=MunicipalBucketReturn.approach(level,state,worker,assigned);
        if(returning!=null)return returning;
        var d=destination(level,state,assigned);var source=supplier(level,state,assigned);
        if(d==null||source==null||!source.id().equals(worker.workplace)||!settledAt(worker,source)||alreadySupplied(level,state,d)
                ||!MunicipalRepairSelection.ready(level,d.facility(),d.job()))return null;
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)
            return new Approach(source,MunicipalRepairSupply.locker(source));
        var water=MunicipalWaterSupply.task(level,state,source,d.item());
        if(water!=null)return new Approach(source,water);
        if(MunicipalRepairProduction.available(level,state,source,d.item()))
            return new Approach(source,MunicipalRepairProduction.bench(source));
        var raw=MunicipalRawSupply.task(level,state,source,d);
        return raw==null?null:new Approach(source,raw.position());
    }
    /** Entity cadence observes native mining attendance between ordinary
     * civilian cursor passes; work cannot progress by repeating one tick. */
    static void rawAttendance(ServerLevel level,CityLifeState state,Civilian worker,RepairJob job){
        if(state.reconstructionCommit||job==null||job.repairCargo!=null)return;
        if(hasConstructionWork(state,job)){
            var d=recoveryDestination(level,state,job);var source=supplier(level,state,job);
            if(d!=null&&source!=null&&settledAt(worker,source))MunicipalRawSupply.work(level,state,d,source,worker);
            return;
        }
        var d=destination(level,state,job);var source=supplier(level,state,job);
        if(d!=null&&source!=null&&MunicipalRepairSelection.ready(level,d.facility(),job)&&source.municipalOreSupplier()&&settledAt(worker,source)
                &&slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())<0
                &&!alreadySupplied(level,state,d)&&!MunicipalRepairProduction.available(level,state,source,d.item()))
            MunicipalRawSupply.work(level,state,d,source,worker);
    }
    static String status(ServerLevel level,CityLifeState state,RepairJob job){
        if(MunicipalBucketReturn.pending(job))return MunicipalBucketReturn.status(level,state,job);
        if(job.repairCargo!=null)return status(job);
        var d=destination(level,state,job);var source=supplier(level,state,job);
        if(d==null||source==null)return status(job);
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)
            return "Finished supplier stock available; physical collection and delivery required.";
        if(MunicipalWaterSupply.task(level,state,source,d.item())!=null)
            return MunicipalWaterSupply.bucketNeeded(level,state,source)
                    ?"Full native reservoir and three actual iron ingots available; the assigned engineer must craft one empty bucket at the original bench."
                    :"Full native workshop reservoir and empty bucket available; the assigned engineer must attend the original reservoir.";
        if(d.item().equals("minecraft:water_bucket")&&MunicipalBucketReturn.returning(level,state,source))
            return "An actual empty bucket is returning from prior refill work; collection waits for its physical workshop deposit.";
        if(d.item().equals("minecraft:water_bucket")&&MunicipalWaterSupply.hasWater(level,state,source))
            return "Workshop reservoir has water; waiting for an ordinary empty bucket and room for its filled result.";
        if(MunicipalRepairProduction.available(level,state,source,d.item()))
            return "Raw materials and native recipe ready; assigned engineer must reach the workshop bench.";
        var raw=MunicipalRawSupply.task(level,state,source,d);
        if(raw!=null)return raw.kind()==MunicipalRawSupply.Kind.MINE?"Finite public ore stock available; assigned engineer must extract it with the actual stock tool."
                :"Native furnace material processing or collection pending; ordinary burn and cooking time required.";
        if(d.item().equals("minecraft:water_bucket")&&source.municipalWaterSupplier())
            return source.municipalRainWaterSupplier()
                    ?"Waiting for a loaded native rain catcher to hold three water levels. Ordinary weather and open sky control replenishment; no water is generated by this job."
                    :"Finite original workshop reservoirs need an actual native refill. This saved supplier has no automatic replenishment or roof retrofit.";
        var recipe=RepairProductionPlan.Recipe.find(d.item()).orElse(null);
        return recipe==null?status(job):"Awaiting finished stock or "+recipe.inputCount+" "+recipe.input+" at the commissioned supplier; intact bench and output space required.";
    }
    static String status(RepairJob job){
        return job.repairCargo==null?"Procurement waits for actual public workshop stock and an eligible worker."
                :"One exact unpaid "+job.repairCargo.item()+" held by its original carrier; awaiting physical delivery or return.";
    }
}
