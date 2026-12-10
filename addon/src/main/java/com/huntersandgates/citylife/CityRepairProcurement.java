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
    static Destination destination(ServerLevel level,CityLifeState state,RepairJob job){
        if(job==null||job.writing||job.complete()||state.repairs.get(job.id)!=job)return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var f=plan.facility(job.facility).orElse(null);
        if(f==null||!supplied(f)||!InfrastructureServer.isReady(level,f.id()))return null;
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
    static boolean supplied(InfrastructurePlan.Facility f){
        return f!=null&&(f.municipalProcurementPilot()||f.municipalOperatingSupplier()
                ||f.municipalOperatingUtilities()&&!CityLifeState.RESIDENTIAL.contains(f.kind().name()));
    }
    static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility target){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return target!=null&&MunicipalPowerService.bound(state,plan)?plan.repairSupplierAt(target.site()).orElse(null):null;
    }
    static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state,Destination target){
        if(target==null)return null;
        if(!target.facility().municipalOperatingSupplier())return supplier(level,state,target.facility());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return !MunicipalPowerService.bound(state,plan)?null:plan.powerGridAt(target.facility().site()).stream()
                .filter(f->depotRecovery(level,state,target.job(),f)).findFirst().orElse(null);
    }
    /** A destroyed supplier locker has no local inventory from which to repair
     * itself. Its original engineer may carry one real public barrel from the
     * same city's commissioned civic depot, with no purchase between public
     * inventories. The retained source remains that actual depot on return. */
    static boolean depotRecovery(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||job==null||source==null||state.repairs.get(job.id)!=job
                ||job.work!=RepairWork.RESTORE_BLOCK||source.kind()!=com.huntersandgates.city.infrastructure.FacilityKind.GOVERNMENT
                ||!source.municipalOperatingUtilities()||plan.facility(source.id()).filter(source::equals).isEmpty())return false;
        var target=plan.facility(job.facility).orElse(null);
        int index=job.repairCargo==null?job.workIndex():job.repairCargo.cursor();
        if(target==null||!target.municipalOperatingSupplier()||!target.site().equals(source.site())
                ||plan.repairSupplierAt(target.site()).filter(target::equals).isEmpty()||index<0||index>=job.blocks.size())return false;
        var original=job.blocks.get(index);var p=original.position();var pos=new BlockPos(p.x(),p.y(),p.z());
        return pos.equals(MunicipalRepairSupply.locker(target))&&"minecraft:barrel".equals(original.block())
                &&MunicipalEquipmentRepair.canonical(target,pos,CityReconstruction.restore(original))!=null
                &&(job.repairCargo==null||"minecraft:barrel".equals(job.repairCargo.item())&&source.id().equals(job.repairCargo.supplier()));
    }
    static boolean missingLocker(ServerLevel level,Destination d){
        return d!=null&&(d.facility().municipalOperatingUtilities()||d.facility().municipalOperatingSupplier())&&d.job().work==RepairWork.RESTORE_BLOCK
                &&d.required().item()==Items.BARREL&&d.position().equals(MunicipalRepairSupply.locker(d.facility()))
                &&level.hasChunkAt(d.position())&&level.getBlockState(d.position()).isAir()&&level.getBlockEntity(d.position())==null;
    }
    static boolean canReceive(ServerLevel level,CityLifeState state,Destination d){
        return d!=null&&(MunicipalRepairSupply.storage(level,state,d.facility())!=null||missingLocker(level,d));
    }
    static InfrastructurePlan.Facility supplier(ServerLevel level,CityLifeState state){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return MunicipalPowerService.bound(state,plan)?plan.repairSupplier().orElse(null):null;
    }
    private static InfrastructurePlan.Facility cargoSupplier(ServerLevel level,CityLifeState state,RepairJob job){
        var cargo=job.repairCargo;if(cargo==null)return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var f=MunicipalPowerService.bound(state,plan)?plan.facility(cargo.supplier()).orElse(null):null;
        return f!=null&&(depotRecovery(level,state,job,f)||plan.repairSupplierAt(f.site()).filter(f::equals).isPresent()
                &&(!"minecraft:bucket".equals(cargo.item())||f.municipalWaterSupplier()))?f:null;
    }
    private static Business company(ServerLevel level,CityLifeState state,Destination d,InfrastructurePlan.Facility source){
        return source==null||d==null?null:state.business(depotRecovery(level,state,d.job(),source)?d.facility().id():source.id());
    }
    private static boolean collector(ServerLevel level,CityLifeState state,Destination d,Civilian worker,InfrastructurePlan.Facility source){
        var company=company(level,state,d,source);
        return worker!=null&&company!=null&&company.facility.equals(worker.workplace)&&company.employees.contains(worker.id);
    }
    static boolean payable(ServerLevel level,CityLifeState state,Destination d,InfrastructurePlan.Facility source){
        var company=company(level,state,d,source);
        return depotRecovery(level,state,d.job(),source)?company!=null&&company.country==d.facility().countryId()
                &&state.publicBalance(d.facility().countryId())>=1&&company.cash<CityLifeState.MAX_MONEY
                :payable(state,d.facility(),company,d.item());
    }
    static boolean collectingAt(ServerLevel level,CityLifeState state,RepairJob job,String facility){
        var d=destination(level,state,job);var source=supplier(level,state,d);
        return source!=null&&job.repairCargo==null&&source.id().equals(facility);
    }
    static int slot(net.minecraft.world.level.block.entity.BarrelBlockEntity barrel,Item item){
        if(barrel==null)return -1;
        for(int i=0;i<barrel.getContainerSize();i++)if(MunicipalRepairSupply.matches(barrel.getItem(i),item))return i;
        return -1;
    }
    static boolean payable(CityLifeState state,InfrastructurePlan.Facility f,Business company,String item){
        return company!=null&&company.country==f.countryId()
                &&RepairMaterialPolicy.canPay(state.publicBalance(f.countryId()),company.cash,company.totalSales,item);
    }
    static boolean alreadySupplied(ServerLevel level,CityLifeState state,Destination d){
        return missingSupply(level,state,d)==0;
    }
    static int missingSupply(ServerLevel level,CityLifeState state,Destination d){
        var stock=MunicipalRepairSupply.storage(level,state,d.facility());
        int available=stock==null?0:MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),d.required().item());
        return Math.max(0,d.required().count()-available);
    }
    static boolean request(ServerLevel level,CityLifeState state,RepairJob job){
        if(job.repairCargo!=null)return true;
        var d=destination(level,state,job);var source=supplier(level,state,d);
        if(d==null||source==null||!source.site().equals(d.facility().site())||!MunicipalRepairSelection.ready(level,d.facility(),job)
                ||!canReceive(level,state,d)
                ||alreadySupplied(level,state,d))return false;
        var company=company(level,state,d,source);var property=state.property(source.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(source.countryId()))||property.locked||property.renter!=null
                ||!InfrastructureServer.isReady(level,source.id())||!payable(level,state,d,source))return false;
        if(job.repairWorker!=null){
            var worker=state.civilian(job.repairWorker);
            if(!collector(level,state,d,worker,source))CityRepairCrew.release(level,state,job);
        }
        // A returning assigned engineer may outlive the source chunk's loaded
        // window. New collections require actual observed stock; an existing
        // reservation waits for a loaded recheck without claiming any item.
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())<0
                &&!MunicipalRepairProduction.available(level,state,source,d.item())
                &&MunicipalRawSupply.task(level,state,source,d.item())==null
                &&(job.repairWorker==null||level.hasChunkAt(MunicipalRepairSupply.locker(source))
                    &&level.hasChunkAt(MunicipalRepairProduction.bench(source))))return false;
        return CityRepairCrew.reserveWorker(level,state,job,state.property(job.facility),company)!=null;
    }
    static boolean settledAt(Civilian worker,InfrastructurePlan.Facility f){
        return worker.trip==null&&worker.destination.isEmpty()&&f.id().equals(worker.location);
    }
    static boolean atLocker(ServerLevel level,Civilian worker,InfrastructurePlan.Facility f){
        return settledAt(worker,f)&&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),f,MunicipalRepairSupply.locker(f));
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    private static boolean pickup(ServerLevel level,CityLifeState state,Destination d,Civilian worker,InfrastructurePlan.Facility source){
        if(d.job().repairCargo!=null||carriedJob(state,worker)!=null||!worker.id.equals(d.job().repairWorker)
                ||!collector(level,state,d,worker,source)||!atLocker(level,worker,source)||alreadySupplied(level,state,d)
                ||!MunicipalRepairSelection.ready(level,d.facility(),d.job()))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        int i=slot(barrel,d.required().item());
        if(i<0||!payable(level,state,d,source))return false;
        var cargo=new RepairCargo(source.id(),worker.id,d.item(),d.index());
        if(d.facility().municipalOperatingUtilities()||d.facility().municipalOperatingSupplier())
            return pickupOperating(level,state,d,source,barrel,i,cargo);
        var removed=barrel.removeItem(i,1);
        if(removed.isEmpty())return false;
        if(!MunicipalRepairSupply.matches(removed,d.required().item())||removed.getCount()!=1){
            var original=barrel.getItem(i);
            if(original.isEmpty())barrel.setItem(i,removed);
            else if(ItemStack.isSameItemSameComponents(original,removed)&&original.getCount()+removed.getCount()<=original.getMaxStackSize()){
                original.grow(removed.getCount());barrel.setChanged();
            }else throw new IllegalStateException("Repair supplier changed during server-thread extraction");
            return false;
        }
        d.job().repairCargo=cargo;barrel.setChanged();changed(level,state);return true;
    }
    /** New utility custody is published only after observing the exact native
     * extraction from the original source entity. Reentrant callbacks cannot
     * pick up twice, and an unknown replacement never creates refundable cargo. */
    private static boolean pickupOperating(ServerLevel level,CityLifeState state,Destination d,
                                           InfrastructurePlan.Facility source,
                                           net.minecraft.world.level.block.entity.BarrelBlockEntity barrel,int slot,RepairCargo cargo){
        if(state.reconstructionCommit||d.job().writing||!level.getServer().isSameThread())return false;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new java.util.ArrayList<>(before);
        var held=before.get(slot);
        after.set(slot,held.getCount()==1?ItemStack.EMPTY:held.copyWithCount(held.getCount()-1));
        d.job().writing=true;state.reconstructionCommit=true;
        try{
            var removed=barrel.removeItem(slot,1);
            if(removed.getCount()!=1||!MunicipalRepairSupply.matches(removed,d.required().item())
                    ||MunicipalRepairSupply.storage(level,state,source)!=barrel||!MunicipalRawSupply.unchanged(barrel,after))return false;
            d.job().repairCargo=cargo;barrel.setChanged();changed(level,state);return true;
        }finally{d.job().writing=false;state.reconstructionCommit=false;}
    }
    private static ItemStack item(RepairCargo cargo){
        var type=BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item()));
        return type==Items.AIR?ItemStack.EMPTY:new ItemStack(type);
    }
    static boolean needsWork(ServerLevel level,Destination d){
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
        var source=cargoSupplier(level,state,job);
        if(source==null)return false;
        var property=state.property(source.id());var company=company(level,state,d,source);
        if(property==null||!property.owner.equals(Owner.publicOwner(source.countryId()))||property.locked||property.renter!=null
                ||!InfrastructureServer.isReady(level,source.id())||!payable(level,state,d,source))return false;
        if(missingLocker(level,d))return CityReconstruction.restoreCarriedUtility(level,state,job,worker,source);
        if(d.facility().municipalOperatingUtilities()||d.facility().municipalOperatingSupplier())
            return deliverOperating(level,state,d,worker,source,company,cargo);
        var barrel=MunicipalRepairSupply.storage(level,state,d.facility());
        if(!MunicipalRepairSupply.insert(barrel,item(cargo)))return false;
        long price=RepairMaterialPolicy.price(cargo.item());
        state.publicFunds.put(d.facility().countryId(),state.publicBalance(d.facility().countryId())-price);
        company.cash+=price;company.totalSales+=price;job.repairCargo=null;changed(level,state);return true;
    }
    /** Reserve saved custody before a callback-capable native insertion. Only
     * an exact insertion into the original authorized inventory earns the
     * material price. An unchanged owner may retain cargo after failed writes;
     * an unknown/foreign physical result never earns a duplicate refund. */
    private static boolean deliverOperating(ServerLevel level,CityLifeState state,Destination d,Civilian worker,
                                            InfrastructurePlan.Facility source,Business company,RepairCargo cargo){
        var job=d.job();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||job.writing||!level.getServer().isSameThread()
                ||!cargo.equals(job.repairCargo)||!MunicipalPowerService.bound(state,plan))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,d.facility());if(barrel==null)return false;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new java.util.ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,item(cargo)))return false;
        var sourceProperty=state.property(source.id());var targetProperty=state.property(d.facility().id());
        String employer=worker.workplace;
        boolean paid=false;job.writing=true;state.reconstructionCommit=true;job.repairCargo=null;
        try{
            MunicipalRawSupply.commit(barrel,before,after);
            if(CityLifeService.state(level.getServer())!=state||InfrastructureServer.planFor(level).orElse(null)!=plan
                    ||state.repairs.get(job.id)!=job||job.workIndex()!=d.index()||job.repairCargo!=null
                    ||!worker.id.equals(job.repairWorker)||state.civilian(worker.id)!=worker
                    ||!worker.workplace.equals(employer)||state.business(employer)!=company||!company.employees.contains(worker.id)
                    ||worker.job!=Job.ENGINEER||worker.routine!=Routine.WORKING||worker.health<16||worker.recoveryUntil>=0
                    ||!CityRepairCrew.incidentFree(state,worker)||CityDevelopment.assigned(state,worker)
                    ||state.property(source.id())!=sourceProperty||state.property(d.facility().id())!=targetProperty
                    ||sourceProperty==null||!sourceProperty.owner.equals(Owner.publicOwner(source.countryId()))
                    ||sourceProperty.locked||sourceProperty.renter!=null||!InfrastructureServer.isReady(level,source.id())
                    ||MunicipalRepairSupply.storage(level,state,d.facility())!=barrel||!MunicipalRawSupply.unchanged(barrel,after)
                    ||!atLocker(level,worker,d.facility())||!stillNeeded(level,d,cargo)||!payable(level,state,d,source))return false;
            long price=RepairMaterialPolicy.price(cargo.item());
            state.publicFunds.put(d.facility().countryId(),state.publicBalance(d.facility().countryId())-price);
            company.cash+=price;company.totalSales+=price;paid=true;return true;
        }finally{
            if(!paid&&state.repairs.get(job.id)==job&&job.repairCargo==null
                    &&MunicipalRepairSupply.storage(level,state,d.facility())==barrel&&MunicipalRawSupply.unchanged(barrel,before))
                job.repairCargo=cargo;
            job.writing=false;state.reconstructionCommit=false;changed(level,state);
        }
    }
    private static boolean returnCargo(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility source){
        var cargo=job.repairCargo;
        if(state.reconstructionCommit||job.writing||cargo==null||!cargo.carrier().equals(worker.id)||!source.id().equals(cargo.supplier())||!atLocker(level,worker,source)
                ||job.emptyBucketCargo()&&(!job.completedWaterRefill()||job.bucketReturnPending()||job.repairWorker!=null||!source.municipalWaterSupplier()))return false;
        job.writing=true;state.reconstructionCommit=true;
        try{
            if(!MunicipalRepairSupply.insert(MunicipalRepairSupply.storage(level,state,source),item(cargo)))return false;
            job.repairCargo=null;worker.lastRoutineSlot=-1;changed(level,state);return true;
        }finally{job.writing=false;state.reconstructionCommit=false;}
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit)return true;
        var d=destination(level,state,job);
        var cargo=job.repairCargo;
        if(cargo!=null){
            if(!cargo.carrier().equals(worker.id)||!stillNeeded(level,d,cargo)||alreadySupplied(level,state,d)){
                CityRepairCrew.release(level,state,job);return recoveryDuty(level,state,worker);
            }
            // If funding disappears, return the unpaid item rather than minting
            // money or claiming that an unaccepted delivery has completed.
            var source=cargoSupplier(level,state,job);
            if(source==null||!payable(level,state,d,source)){
                CityRepairCrew.release(level,state,job);return recoveryDuty(level,state,worker);
            }
            if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
            if(settledAt(worker,d.facility())){
                worker.routine=Routine.WORKING;deliver(level,state,d,worker);return true;
            }
            if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,d.facility().id());}
            return true;
        }
        if(d==null||alreadySupplied(level,state,d))return false;
        if(!MunicipalRepairSelection.ready(level,d.facility(),job))return true;
        var source=supplier(level,state,d);
        if(source==null||!collector(level,state,d,worker,source))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settledAt(worker,source)){
            worker.routine=Routine.WORKING;
            if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)pickup(level,state,d,worker,source);
            else if(!MunicipalRepairProduction.produce(level,state,d,source,worker))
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
        if(job==null||job.writing||worker.health<16||worker.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,worker)
                ||worker.routine==Routine.EVACUATING||worker.routine==Routine.SHELTERED||worker.routine==Routine.RESPONDING)return false;
        var source=cargoSupplier(level,state,job);
        if(source==null||!InfrastructureServer.isReady(level,source.id()))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(settledAt(worker,source)){
            worker.routine=Routine.WORKING;returnCargo(level,state,job,worker,source);return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    /** Select the original finite cargo's intended endpoint without claiming
     * attendance there. Transit authorization needs this before arrival;
     * physical approach and inventory callbacks still require settledAt. */
    static InfrastructurePlan.Facility carriedDestination(ServerLevel level,CityLifeState state,Civilian worker,RepairJob assigned){
        var carried=carriedJob(state,worker);if(carried==null)return null;
        var cargo=carried.repairCargo;var d=destination(level,state,carried);
        return assigned==carried&&stillNeeded(level,d,cargo)&&!alreadySupplied(level,state,d)?d.facility():cargoSupplier(level,state,carried);
    }
    record Approach(InfrastructurePlan.Facility facility,BlockPos position){}
    static Approach approach(ServerLevel level,CityLifeState state,Civilian worker,RepairJob assigned){
        if(worker.health<16||worker.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,worker)
                ||worker.routine==Routine.EVACUATING||worker.routine==Routine.SHELTERED||worker.routine==Routine.RESPONDING)return null;
        var carried=carriedJob(state,worker);
        if(carried!=null){
            var f=carriedDestination(level,state,worker,assigned);
            return f!=null&&settledAt(worker,f)?new Approach(f,MunicipalRepairSupply.locker(f)):null;
        }
        if(assigned!=null&&assigned.bucketReturnPending())return MunicipalBucketReturn.approach(level,state,assigned,worker);
        var d=destination(level,state,assigned);var source=supplier(level,state,d);
        if(d==null||source==null||!collector(level,state,d,worker,source)||!settledAt(worker,source)||alreadySupplied(level,state,d)
                ||!MunicipalRepairSelection.ready(level,d.facility(),d.job()))return null;
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)
            return new Approach(source,MunicipalRepairSupply.locker(source));
        if(MunicipalRepairProduction.available(level,state,source,d.item()))
            return new Approach(source,MunicipalRepairProduction.bench(source));
        var raw=MunicipalRawSupply.task(level,state,source,d.item());
        return raw==null?null:new Approach(source,raw.position());
    }
    /** Entity cadence observes native mining attendance between ordinary
     * civilian cursor passes; work cannot progress by repeating one tick. */
    static void rawAttendance(ServerLevel level,CityLifeState state,Civilian worker,RepairJob job){
        if(state.reconstructionCommit||job==null||job.repairCargo!=null)return;
        var d=destination(level,state,job);var source=supplier(level,state,d);
        if(d!=null&&source!=null&&MunicipalRepairSelection.ready(level,d.facility(),job)&&source.municipalOreSupplier()&&settledAt(worker,source)
                &&slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())<0
                &&!alreadySupplied(level,state,d)&&!MunicipalRepairProduction.available(level,state,source,d.item()))
            MunicipalRawSupply.work(level,state,d,source,worker);
    }
    static String status(ServerLevel level,CityLifeState state,RepairJob job){
        if(job.repairCargo!=null)return status(job);
        var d=destination(level,state,job);var source=supplier(level,state,d);
        if(d==null||source==null)return status(job);
        if(slot(MunicipalRepairSupply.storage(level,state,source),d.required().item())>=0)
            return "Finished supplier stock available; physical collection and delivery required.";
        if(MunicipalRepairProduction.available(level,state,source,d.item()))
            return "Raw materials and native recipe ready; assigned engineer must reach the workshop bench.";
        var raw=MunicipalRawSupply.task(level,state,source,d.item());
        if(raw!=null)return switch(raw.kind()){
            case MINE->"Finite public ore stock available; assigned engineer must extract it with the actual stock tool.";
            case FURNACE->"Native furnace material processing or collection pending; ordinary burn and cooking time required.";
            case WATER->"Actual water and an empty bucket are ready; the assigned engineer must attend the selected collector or intake.";
        };
        if(MunicipalWaterSupply.WATER.equals(d.item())&&source.municipalWaterSupplier())
            return MunicipalWaterSupply.hasWater(level,state,source)
                    ?"Actual water is available; waiting for an ordinary empty bucket or its materials and room for the filled result."
                    :"Awaiting finished water stock or an available original collector or intake. Empty sources do not refill on a timer.";
        var recipe=RepairProductionPlan.specification(d.item()).orElse(null);
        return recipe==null?status(job):"Awaiting finished stock or "+recipe.describe()+" at the commissioned supplier; intact bench and output space required.";
    }
    static String status(RepairJob job){
        if(job.bucketReturnPending())return "Refill complete; an assigned engineer must collect one actual empty bucket from the civic locker.";
        if(job.emptyBucketCargo())return "One actual empty bucket is held by its original carrier for unpaid return to the workshop.";
        return job.repairCargo==null?"Procurement waits for actual public workshop stock and an eligible worker."
                :"One exact unpaid "+job.repairCargo.item()+" held by its original carrier; awaiting physical delivery or return.";
    }
}
