package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeState.RepairBlock;
import com.huntersandgates.citylife.CityLifeState.RepairJob;
import com.huntersandgates.citylife.CityLifeState.RepairWork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** One effective original record on the existing job. Only a recorded floor
 * directly supporting the current door may execute ahead of its saved prefix. */
final class MunicipalRepairSelection {
    record Target(int headCursor,int index,RepairBlock record,BlockPos position,BlockState original,
                  MunicipalRepairSupply.Required required,MunicipalRepairUnit.Unit unit){}
    private MunicipalRepairSelection(){}

    static Target at(InfrastructurePlan.Facility facility,RepairJob job,int index){
        if(job==null||index<0||index>=job.blocks.size())return null;
        var record=job.blocks.get(index);var p=record.position();var pos=new BlockPos(p.x(),p.y(),p.z());
        var original=CityReconstruction.restore(record);
        var required=MunicipalRepairSupply.requiredItem(facility,pos,original);
        return new Target(job.cursor,index,record,pos,original,required,required==null?null:
                MunicipalRepairUnit.resolve(facility,pos,required.replacement()));
    }
    static Target current(InfrastructurePlan.Facility facility,RepairJob job){
        return job==null||job.complete()||job.writing||job.supportState()&&!facility.municipalStructuralRepairPilot()
                ?null:at(facility,job,job.workIndex());
    }
    private static MunicipalRepairUnit.Inspection head(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        var target=at(facility,job,job.cursor);
        return MunicipalRepairUnit.inspect(level,facility,target==null?null:target.unit());
    }
    /** Called only by the existing reconstruction cursor. A UI read never
     * selects work, spends money, assigns a worker or changes original order. */
    static boolean refresh(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        if(job.writing||job.complete()||job.work!=RepairWork.RESTORE_BLOCK||!facility.municipalStructuralRepairPilot())return false;
        if(job.supportIndex>=0){
            var selected=at(facility,job,job.supportIndex);
            // Retain the original future index until its exact unpaid cargo
            // physically returns. Incompatible fragments remain inspection holds.
            if(job.repairCargo==null&&selected!=null&&MunicipalRepairUnit.completed(level,facility,selected.unit())){
                job.supportIndex=-1;return true;
            }
            return false;
        }
        var current=at(facility,job,job.cursor);
        if(current==null||current.unit()==null||current.unit().cells().size()!=2
                ||!(current.original().getBlock() instanceof DoorBlock))return false;
        var inspection=head(level,facility,job);
        if(inspection.hold()!=MunicipalRepairUnit.Hold.SUPPORT)return false;
        for(int index=job.cursor+1;index<job.blocks.size();index++){
            if(!job.supports(job.cursor,index)||job.paidAhead.contains(index))continue;
            var selected=at(facility,job,index);
            if(selected==null||!selected.position().equals(inspection.support())||selected.required()==null
                    ||selected.unit()==null||selected.unit().cells().size()!=1
                    ||MunicipalRepairUnit.blocked(level,facility,selected.unit())!=null
                    ||!selected.required().replacement().isFaceSturdy(level,selected.position(),Direction.UP))return false;
            job.supportIndex=index;return true;
        }
        return false;
    }
    /** Known selected work may wait for ordinary loading/occupancy/protection;
     * a foreign or no-longer-needed parent does not authorize another pickup. */
    static boolean pending(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        if(job.supportIndex<0)return true;
        if(!facility.municipalStructuralRepairPilot()||!job.supports(job.cursor,job.supportIndex))return false;
        var inspection=head(level,facility,job);
        return switch(inspection.hold()){
            case SUPPORT -> inspection.support().equals(at(facility,job,job.supportIndex).position());
            case UNLOADED,UNREADY,UNSAFE,OCCUPIED -> true;
            default -> false;
        };
    }
    static boolean ready(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        if(job.supportIndex<0)return true;
        var selected=current(facility,job);
        if(selected==null||selected.required()==null||selected.unit()==null||selected.unit().cells().size()!=1
                ||!job.supports(job.cursor,selected.index()))return false;
        var inspection=head(level,facility,job);
        return inspection.hold()==MunicipalRepairUnit.Hold.SUPPORT&&selected.position().equals(inspection.support())
                &&MunicipalRepairUnit.blocked(level,facility,selected.unit())==null
                &&selected.required().replacement().isFaceSturdy(level,selected.position(),Direction.UP);
    }
    static boolean paidHeadPresent(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        var target=at(facility,job,job.cursor);
        return facility.municipalStructuralRepairPilot()&&job.paidAhead.contains(job.cursor)
                &&target!=null&&target.required()!=null&&MunicipalRepairUnit.completed(level,facility,target.unit());
    }
    static String status(ServerLevel level,InfrastructurePlan.Facility facility,RepairJob job){
        if(job.supportIndex>=0){
            var target=at(facility,job,job.supportIndex);
            if(target!=null&&MunicipalRepairUnit.completed(level,facility,target.unit()))
                return job.repairCargo!=null?"The supporting floor is present; its unpaid carried material must physically return before the door resumes."
                        :"The supporting floor is present; the original door remains pending inspection.";
            String blocked=MunicipalRepairUnit.blocked(level,facility,target==null?null:target.unit());
            if(blocked!=null)return "Repair held: "+blocked;
            var inspection=head(level,facility,job);
            if(inspection.hold()!=MunicipalRepairUnit.Hold.SUPPORT)return "Repair held: "+
                    (inspection.message()==null?"The selected support no longer matches the original door's current need.":inspection.message());
            return "The door is missing its native support; the engineer must restore the exact recorded floor using its own material and work fee.";
        }
        if(!job.paidAhead.isEmpty())return "Completed and inspected paid repairs: "+job.restored+
                "; additional supporting floors physically restored and paid: "+job.paidAhead.size()+". Their original records remain pending inspection; no second material or fee is due.";
        return null;
    }
}
