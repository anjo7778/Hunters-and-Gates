package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A temporary worksite duty on the existing repair job, household identity,
 * employer, civilian scheduler and normal paid transport. A reservation
 * alone cannot restore a block: native attendance is mandatory. */
final class CityRepairCrew {
    private CityRepairCrew(){}
    private static RepairJob assigned(CityLifeState state,Civilian person){
        if(person.job!=Job.ENGINEER)return null;
        for(var job:state.repairs.values())if(person.id.equals(job.repairWorker))return job;
        return null;
    }
    private static BlockPos point(RepairJob job){
        var p=job.blocks.get(job.workIndex()).position();return new BlockPos(p.x(),p.y(),p.z());
    }
    static boolean incidentFree(CityLifeState state,Civilian person){
        return state.incidents.values().stream().noneMatch(i->i.status!=IncidentStatus.CLOSED
                &&(i.affected.contains(person.id)||i.workers.contains(person.id)));
    }
    private static boolean employer(ServerLevel level,CityLifeState state,Property site,Business company){
        if(site==null||company==null||company.job!=Job.ENGINEER)return false;
        var property=state.property(company.facility);
        return property!=null&&property.kind.equals("WORKSHOP")&&property.country==site.country&&property.city==site.city
                &&property.owner.kind()!=OwnerKind.PLAYER&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,company.facility);
    }
    private static boolean eligible(CityLifeState state,Civilian worker,Business company){
        return worker!=null&&worker.job==Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&!CityDevelopment.assigned(state,worker)
                &&company.employees.contains(worker.id)&&company.facility.equals(worker.workplace)
                &&(worker.routine==Routine.WORKING||worker.routine==Routine.COMMUTING)&&incidentFree(state,worker);
    }
    static boolean ownsRoadIntent(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        return MunicipalRoadRepair.work(job)&&job.roadAccess!=null&&worker!=null&&worker.id.equals(job.roadAccess.carrier)
                &&valid(level,state,job,worker,state.business(worker.workplace));
    }
    static void release(ServerLevel level,CityLifeState state,RepairJob job){
        if(job.repairWorker==null)return;
        var person=state.civilian(job.repairWorker);job.repairWorker=null;
        var body=person==null?null:CityLifeService.transitBody(level,person.id);if(body!=null)MunicipalRoadWork.releaseIntent(body);
        if(person!=null&&(person.routine==Routine.WORKING||person.routine==Routine.COMMUTING)){
            // Do not cancel, refund, move or erase an active native trip.
            if(person.trip==null&&person.destination.equals(job.facility))person.destination="";
            person.lastRoutineSlot=-1;
        }
        state.changed();SocietyServices.changed(level.getServer());
    }
    private static boolean valid(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Business company){
        if(job.writing||worker==null||!worker.id.equals(job.repairWorker)||state.repairs.get(job.id)!=job
                ||!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null)))return false;
        if(MunicipalBucketReturn.pending(job))return MunicipalBucketReturn.valid(level,state,job,worker,company)
                &&employer(level,state,state.property(job.facility),company)&&eligible(state,worker,company);
        if(job.complete())return false;
        var f=InfrastructureServer.facility(level,job.facility).orElse(null);var p=state.property(job.facility);
        if(MunicipalRoadRepair.work(job))return MunicipalRoadRepair.valid(level,state,job)&&MunicipalRoadRepair.required(level,state,job)!=null
                &&p!=null&&(job.roadAccess!=null&&job.roadAccess.placed||state.publicBalance(p.country)>=1)
                &&employer(level,state,p,company)&&(job.roadAccess!=null&&job.roadAccess.placed||company.cash<CityLifeState.MAX_MONEY)&&eligible(state,worker,company)
                &&(job.roadAccess==null||job.roadAccess.carrier==null||worker.id.equals(job.roadAccess.carrier))
                &&(worker.trip==null||job.facility.equals(worker.destination)||worker.workplace.equals(worker.destination)
                    &&(job.repairCargo==null||job.roadAccess!=null&&(job.roadAccess.tool==null||job.roadAccess.backfilled()||job.roadAccess.recovery!=null||MunicipalRoadCoverSupply.active(job))));
        return f!=null&&p!=null&&p.owner.equals(Owner.publicOwner(p.country))&&!p.locked&&p.renter==null
                &&(!job.supportState()||f.municipalStructuralRepairPilot())
                &&InfrastructureServer.isReady(level,job.facility)&&MunicipalRepairSupply.required(f,point(job))
                &&(job.work()!=RepairWork.WATER_REFILL||MunicipalWaterMaintenance.required(f,point(job)))
                &&(job.work()==RepairWork.WATER_REFILL||MunicipalRepairSupply.requiredItem(f,point(job),CityReconstruction.restore(job.blocks.get(job.workIndex())))!=null)
                &&state.publicBalance(p.country)>=1&&employer(level,state,p,company)&&company.cash<CityLifeState.MAX_MONEY&&eligible(state,worker,company)
                &&(worker.trip==null||job.facility.equals(worker.destination)
                    ||f.municipalProcurementPilot()&&job.repairCargo==null&&worker.workplace.equals(worker.destination));
    }
    static Business provider(ServerLevel level,CityLifeState state,RepairJob job,Property site){
        var worker=job.repairWorker==null?null:state.civilian(job.repairWorker);
        if(worker!=null){
            var existing=state.business(worker.workplace);
            if(valid(level,state,job,worker,existing))return existing;
        }
        return state.businesses.values().stream().filter(b->employer(level,state,site,b)&&b.cash<CityLifeState.MAX_MONEY)
                .sorted(Comparator.comparing((Business b)->b.employees.stream().map(state::civilian)
                        .noneMatch(c->eligible(state,c,b)&&c.trip==null&&c.destination.isEmpty()
                                &&c.routine==Routine.WORKING&&b.facility.equals(c.location)&&assigned(state,c)==null
                                &&CityRepairProcurement.carriedJob(state,c)==null))
                        .thenComparing(Business::facility)).findFirst().orElse(null);
    }
    static void reserveRoadRecovery(ServerLevel level,CityLifeState state,RepairJob job){
        var a=job.roadAccess;var r=a==null?null:a.recovery;
        if(r==null||r.successor!=null||state.reconstructionCommit||job.writing||job.repairWorker!=null||a.uncertain)return;
        var source=CityRepairProcurement.supplier(level,state,job.facility);var site=state.property(job.facility);
        var company=source==null?null:state.business(source.id());
        if(!employer(level,state,site,company)||!MunicipalRoadRepair.valid(level,state,job))return;
        var worker=company.employees.stream().map(state::civilian)
                .filter(c->c!=null&&!CityLifeService.retainsNativeCustody(level.getServer(),c.id))
                .filter(c->eligible(state,c,company)&&c.trip==null&&c.destination.isEmpty()&&c.routine==Routine.WORKING
                    &&company.facility.equals(c.location)&&assigned(state,c)==null&&CityRepairProcurement.carriedJob(state,c)==null)
                .filter(c->{var body=CityLifeService.transitBody(level,c.id);return body!=null&&body.isAlive()&&!body.isPassenger()
                    &&body.getMainHandItem().isEmpty()&&source.usableBounds().contains(body.position());})
                .min(Comparator.comparing(Civilian::id)).orElse(null);
        if(worker==null)return;
        var body=CityLifeService.transitBody(level,worker.id);
        r.successor=worker.id;a.carrier=worker.id;job.repairWorker=worker.id;
        body.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job.id);
        state.changed();SocietyServices.changed(level.getServer());
    }
    /** Reserve at most one existing on-duty local engineer; otherwise wait.
     * A real native trip is requested by the existing person's scheduler. */
    static Civilian reserveWorker(ServerLevel level,CityLifeState state,RepairJob job,Property site,Business company){
        Civilian worker=job.repairWorker==null?null:state.civilian(job.repairWorker);
        if(job.repairWorker!=null&&!valid(level,state,job,worker,company)){release(level,state,job);worker=null;}
        if(!employer(level,state,site,company))return null;
        if(worker==null){
            if(job.repairCargo!=null)return null;
            worker=company.employees.stream().map(state::civilian)
                    .filter(c->c!=null&&(job.roadAccess==null||job.roadAccess.carrier==null||c.id.equals(job.roadAccess.carrier)))
                    .filter(c->eligible(state,c,company)&&c.trip==null&&c.destination.isEmpty()
                            &&c.routine==Routine.WORKING&&(company.facility.equals(c.location)
                                ||MunicipalBucketReturn.pending(job)&&job.facility.equals(c.location))&&assigned(state,c)==null
                            &&CityRepairProcurement.carriedJob(state,c)==null)
                    .min(Comparator.comparing((Civilian c)->MunicipalBucketReturn.pending(job)&&!job.facility.equals(c.location))
                            .thenComparing(Civilian::id)).orElse(null);
            if(worker==null)return null;
            job.repairWorker=worker.id;state.changed();SocietyServices.changed(level.getServer());
        }
        return worker;
    }
    static Civilian readyWorker(ServerLevel level,CityLifeState state,RepairJob job,Property site,Business company){
        if(job.repairCargo!=null)return null;
        var worker=reserveWorker(level,state,job,site,company);
        if(worker==null)worker=CityDevelopment.yieldForWorkshopAssetRepair(level,state,job,company);
        if(worker==null||worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(job.facility))return null;
        var body=CityLifeService.transitBody(level,worker.id);
        var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
        return worker.routine==Routine.WORKING&&facility!=null&&present(level,body,facility,point(job))?worker:null;
    }
    /** Called once in the existing civilian cursor, before ordinary work/home.
     * Arrival is updated only by the original transport owner. */
    static boolean duty(ServerLevel level,CityLifeState state,Civilian person){
        var job=assigned(state,person);
        // Native callbacks cannot release or advance another repair assignment
        // while its owner is settling a material exchange or construction write.
        if(state.reconstructionCommit)return job!=null||CityRepairProcurement.carriedJob(state,person)!=null;
        if(job==null)job=MunicipalBucketReturn.reserveAtWorksite(level,state,person);
        if(job==null)return CityRepairProcurement.recoveryDuty(level,state,person);
        if(job.writing)return true;
        var company=state.business(person.workplace);
        if(!valid(level,state,job,person,company)){release(level,state,job);return CityRepairProcurement.recoveryDuty(level,state,person);}
        if(MunicipalRoadWork.duty(level,state,job,person))return true;
        if(CityRepairProcurement.duty(level,state,job,person))return true;
        var server=level.getServer();
        if(person.trip!=null)CityLifeService.updateTrip(server,state,person);
        if(person.trip==null){
            if(job.facility.equals(person.location)&&person.destination.isEmpty())person.routine=Routine.WORKING;
            else{
                person.routine=Routine.COMMUTING;
                CityLifeService.travel(server,state,person,job.facility);
            }
        }
        state.changed();return true;
    }
    static boolean present(ServerLevel level,Villager body,InfrastructurePlan.Facility facility,BlockPos target){
        if(body==null||!body.isAlive()||body.isRemoved()||body.isPassenger()||body.level()!=level
                ||!level.hasChunkAt(body.blockPosition())||!level.hasChunkAt(target)
                ||!facility.usableBounds().contains(body.position())||body.distanceToSqr(Vec3.atCenterOf(target))>36)return false;
        if(!loadedBetween(level,body.blockPosition(),target))return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target);
    }
    static boolean loadedBetween(ServerLevel level,BlockPos first,BlockPos last){
        for(int x=Math.floorDiv(Math.min(first.getX(),last.getX()),16);x<=Math.floorDiv(Math.max(first.getX(),last.getX()),16);x++)
            for(int z=Math.floorDiv(Math.min(first.getZ(),last.getZ()),16);z<=Math.floorDiv(Math.max(first.getZ(),last.getZ()),16);z++)
                if(!level.hasChunk(x,z))return false;
        return true;
    }
    /** Preserve real nearby movement; a blocked path leaves the job waiting.
     * No teleport, creation of a second body, forced chunk or simulated repair. */
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian worker,Villager body){
        if(body.isPassenger()||!body.isAlive()||level.getEntity(worker.id)!=body)return false;
        var job=assigned(state,worker);
        if(state.reconstructionCommit)return job!=null||CityRepairProcurement.carriedJob(state,worker)!=null;
        boolean validJob=job!=null&&valid(level,state,job,worker,state.business(worker.workplace));
        if(validJob&&job.roadAccess!=null&&(job.roadAccess.placed||job.roadAccess.tool==null&&(job.repairCargo!=null||MunicipalToolProduction.requested(level,state,job,CityRepairProcurement.supplier(level,state,job.facility),worker))||job.roadAccess.backfilled()))
            return MunicipalRoadWork.navigate(level,state,job,worker,body);
        var supply=CityRepairProcurement.approach(level,state,worker,validJob?job:null);
        if(supply!=null){
            if(validJob)CityRepairProcurement.rawAttendance(level,state,worker,job);
            return navigate(level,worker,body,supply.facility(),supply.position());
        }
        if(validJob&&MunicipalRoadRepair.work(job))return MunicipalRoadRepair.navigate(level,state,job,worker,body);
        if(!validJob||MunicipalBucketReturn.pending(job)||worker.trip!=null||!worker.destination.isEmpty()||!job.facility.equals(worker.location))return false;
        var facility=InfrastructureServer.facility(level,job.facility).orElseThrow();
        var salvage=MunicipalStorageRecovery.prepare(level,state,job);
        if(salvage!=null)return MunicipalStorageRecovery.navigate(level,worker,body,salvage);
        var hardware=MunicipalWorkshopProduction.approach(level,state,job);
        return navigate(level,worker,body,facility,hardware==null?point(job):hardware);
    }
    static boolean navigate(ServerLevel level,Civilian worker,Villager body,InfrastructurePlan.Facility facility,BlockPos target){
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(present(level,body,facility,target)){
            if(facility.municipalForestry())MunicipalForestrySupply.holdAttendance(level,worker,body,facility,target);
            body.getNavigation().stop();body.getLookControl().setLookAt(target.getX()+.5,target.getY()+.5,target.getZ()+.5);return true;
        }
        // Material-backed floors and ceilings need an adjacent safe stance at
        // a different elevation. Search only this loaded reserved building;
        // native navigation still decides whether the actual route is usable.
        var candidates=new ArrayList<BlockPos>();
        int[] rises=facility.municipalStructuralRepairPilot()?new int[]{0,1,-1,-2,-3,-4}:new int[]{0};
        for(int rise:rises)for(Direction direction:Direction.Plane.HORIZONTAL)for(int distance=2;distance<=4;distance++){
            var approach=target.relative(direction,distance).above(rise);
            var feet=Vec3.atBottomCenterOf(approach);
            if(!facility.usableBounds().contains(feet)||feet.distanceToSqr(Vec3.atCenterOf(target))>36
                    ||!CityLifeService.safeSpawn(level,approach,body)||!loadedBetween(level,approach,target))continue;
            var hit=level.clip(new ClipContext(feet.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(target),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(target))continue;
            candidates.add(approach);
        }
        candidates.sort(Comparator.comparingDouble(pos->body.distanceToSqr(Vec3.atBottomCenterOf(pos))));
        for(var best:candidates){
            var reachable=body.getNavigation().createPath(best,0);
            if(reachable==null||!reachable.canReach()||!reachable.getTarget().equals(best)||reachable.getEndNode()==null
                    ||!reachable.getEndNode().asBlockPos().equals(best))continue;
            var active=body.getNavigation().getPath();
            if(active!=null&&!active.getTarget().equals(best))body.getNavigation().stop();
            // A broad transit radius can stop behind the valve that obscures
            // the cistern. The existing native worksite arrival remains exact.
            HunterCityTravel.navigateTransit(level,body,best,.25);
            if(facility.municipalForestry())MunicipalForestrySupply.retainIntent(level,worker,body,facility,target,best);
            return true;
        }
        body.getNavigation().stop();return true;
    }
}
