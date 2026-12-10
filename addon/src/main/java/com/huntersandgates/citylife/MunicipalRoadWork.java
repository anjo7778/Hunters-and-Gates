package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Actual attended excavation and finite native-inventory backfill. The
 * ordinary repair and transport owners retain the worker, fare and payment.
 * Automatic observation remains separate from qualification of this owner. */
final class MunicipalRoadWork {
    private record Work(CityLifeState state,RepairJob job,int index,MunicipalOrePolicy.Work ticks){}
    private static final Map<ServerLevel,Map<UUID,Work>> WORK=new WeakHashMap<>();
    private MunicipalRoadWork(){}
    static void stopped(ServerLevel level){WORK.remove(level);}
    /** The existing signal/physical road owner derives this local closure
     * directly from saved work progress. Coarse incident closures stay owned
     * by their existing incidents; a one-cell trench never closes an entire
     * 256-block service region or invents a route around its physical hole. */
    static boolean mayDrive(ServerLevel level,CityLifeState state,Vec3 from,Vec3 direction,List<AABB> nativeBodies){
        if(state==null)return true;var movement=direction.multiply(1,0,1).normalize().scale(12);
        var bodies=nativeBodies==null?List.of(new AABB(from.x-1,from.y,from.z-1,from.x+1,from.y+2.5,from.z+1)):nativeBodies;
        for(var job:state.repairs.values()){
            var a=job.roadAccess;
            if(a==null||job.complete()||a.excavation==0||surfaceRestored(level,a))continue;
            var area=new AABB(pos(a.parts.getFirst()));for(var part:a.parts)area=area.minmax(new AABB(pos(part)));
            for(var box:bodies)if(box.inflate(.15,.1,.15).expandTowards(movement).intersects(area))return false;
        }
        return true;
    }
    static boolean mayCross(ServerLevel level,CityLifeState state,Entity body,Vec3 from,Vec3 target){
        if(state==null)return true;
        for(var job:state.repairs.values()){
            var a=job.roadAccess;
            if(a==null||job.complete()||a.excavation==0||surfaceRestored(level,a))continue;
            var first=pos(a.parts.getFirst());var area=new AABB(first);
            for(var part:a.parts)area=area.minmax(new AABB(pos(part)));
            area=area.inflate(.4,.1,.4);
            if(area.contains(from)&&!area.contains(target))continue; // Preserve a native escape from the work area.
            if(!area.contains(from)&&!area.contains(target)&&area.clip(from,target).isEmpty())continue;
            var worker=a.carrier==null?null:state.civilian(a.carrier);
            if(body!=null&&worker!=null&&worker.id.equals(job.repairWorker)&&worker.id.equals(body.getUUID())
                    &&level.getEntity(worker.id)==body&&body.isAlive()&&!body.isRemoved()
                    &&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))continue;
            return false;
        }
        return true;
    }

    /** Progress is a receipt of earlier writes, never a current surface proof.
     * An unloaded or newly damaged cover keeps the actual work zone closed. */
    private static boolean surfaceRestored(ServerLevel level,MunicipalRoadAccessState a){
        if(!a.backfilled())return false;
        for(int index=0;index<a.parts.size();index++){
            var part=a.parts.get(index);var target=pos(part);
            if(!level.hasChunkAt(target))return false;
            var actual=level.getBlockState(target);
            if(!actual.equals(CityReconstruction.restore(part.after()))
                    &&!((a.harvested&(1L<<index))==0&&actual.equals(CityReconstruction.restore(part.before()))))return false;
        }
        return true;
    }

    /** Reinspect only the recorded completed suffix. A second absence is a
     * fresh finite backfill obligation; it never rerolls harvested loot. */
    private static void refreshBackfill(ServerLevel level,CityLifeState state,RepairJob job){
        var a=job.roadAccess;
        if(a==null||!a.placed||a.backfill==0||a.pendingCount!=0||a.coverCargo!=null||a.coverUnsettled!=null||a.uncertain)return;
        for(int index=a.parts.size()-1;index>=a.parts.size()-a.backfill;index--){
            var part=a.parts.get(index);var target=pos(part);if(!level.hasChunkAt(target))return;
            var actual=level.getBlockState(target);
            if(actual.equals(CityReconstruction.restore(part.after()))
                    ||(a.harvested&(1L<<index))==0&&actual.equals(CityReconstruction.restore(part.before())))continue;
            a.backfill=a.parts.size()-1-index;a.supplyIndex=-1;changed(level,state);return;
        }
    }

    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    private static boolean current(ServerLevel level,CityLifeState state,RepairJob job){
        return level.getServer().isSameThread()&&CityLifeService.state(level.getServer())==state
                &&state.repairs.get(job.id)==job&&!job.writing&&!job.complete()&&job.roadAccess!=null
                &&!job.roadAccess.uncertain&&MunicipalRoadRepair.valid(level,state,job)
                &&MunicipalRoadAccess.geometry(level,state,job)!=null;
    }
    private static Villager body(ServerLevel level,CityLifeState state,RepairJob job){
        var access=job.roadAccess;var person=state.civilian(job.repairWorker);
        if(person==null||!person.id.equals(access.carrier)||person.health<16||person.recoveryUntil>=0
                ||person.trip!=null||!person.destination.isEmpty()||!person.location.equals(job.facility)
                ||person.routine!=Routine.WORKING||!CityRepairCrew.incidentFree(state,person))return null;
        var body=CityLifeService.transitBody(level,person.id);
        return body!=null&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&body.onGround()
                &&level.getEntity(person.id)==body&&level.isPositionEntityTicking(body.blockPosition())?body:null;
    }
    private static BlockPos pos(MunicipalRoadAccessState.Part part){var p=part.before().position();return new BlockPos(p.x(),p.y(),p.z());}
    static boolean attended(ServerLevel level,Villager body,BlockPos position){
        if(body==null||!MunicipalRoadAccess.proved(level,MunicipalDistributionServer.roadPlanFor(level,CityLifeService.state(level.getServer())).map(com.huntersandgates.transport.roads.RoadConstructionPlan::fingerprint).orElse(""),position)
                ||body.distanceToSqr(Vec3.atCenterOf(position))>36||!CityRepairCrew.loadedBetween(level,body.blockPosition(),position))return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(position),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(position);
    }
    private static boolean protectedOrOccupied(ServerLevel level,BlockPos position){
        return !level.getWorldBorder().isWithinBounds(position)||level.isOutsideBuildHeight(position)
                ||TrainingService.blocksAt(level,position)||com.huntersandgates.tournament.TournamentService.protectedBlock(level,position)
                ||level.getBlockEntity(position)!=null
                ||!level.getEntities((Entity)null,new AABB(position),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    /** One pending receipt owns a confirmed actual loot stack until native
     * inventory accepts it. Clear that receipt before native publication. */
    private static boolean flush(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        var a=job.roadAccess;if(a.pendingCount==0)return true;
        var part=a.parts.get(a.pendingPart);var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(part.item()));
        var actual=new ItemStack(item,a.pendingCount);var owner=new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint());
        MunicipalRoadMaterial.mark(actual,owner);int index=a.pendingPart;
        a.pendingCount=0;a.pendingPart=-1;a.pendingBackfill=false;
        try{MunicipalRoadMaterial.put(body.getInventory(),actual,owner);}
        finally{if(!actual.isEmpty()){a.pendingPart=index;a.pendingCount=actual.getCount();a.pendingBackfill=a.placed;}changed(level,state);}
        return actual.isEmpty();
    }
    static int advance(ServerLevel level,CityLifeState state,RepairJob job){
        if(!current(level,state,job))return 0;
        refreshBackfill(level,state,job);
        var a=job.roadAccess;var property=state.property(job.facility);var company=CityRepairCrew.provider(level,state,job,property);
        if(company==null)return 0;
        var worker=CityRepairCrew.reserveWorker(level,state,job,property,company);if(worker==null)return 0;
        if(a.carrier==null){a.carrier=worker.id;changed(level,state);}
        if(!a.carrier.equals(worker.id))return 0;
        if(a.placed){
            if(a.backfilled())return finish(level,state,job,worker)?1:0;
            var body=body(level,state,job);if(body==null)return 0;
            if(!flush(level,state,job,body)||!MunicipalRoadCoverSupply.deliver(level,state,job,body))return 0;
            backfill(level,state,job,body);return 0;
        }
        if(!MunicipalRoadRepair.cargo(job,worker)){CityRepairProcurement.request(level,state,job);return 0;}
        var body=body(level,state,job);if(body==null||a.tool==null
                ||MunicipalRoadTool.ownership(body.getMainHandItem()).filter(a.tool::equals).isEmpty())return 0;
        if(!flush(level,state,job,body))return 0;
        var original=CityReconstruction.restore(job.blocks.getFirst());
        if(level.getBlockState(MunicipalRoadRepair.point(job)).equals(original)){
            // External restoration incurs no second material charge or work fee.
            a.placed=true;a.excavation=a.parts.size();changed(level,state);return 0;
        }
        if(a.excavation<a.parts.size()){excavate(level,state,job,body);return 0;}
        return MunicipalRoadRepair.advanceExposed(level,state,job);
    }
    /** Original supplier attendance and native tool transfer precede departure.
     * Return travel uses the same existing person and paid transport owner. */
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(job.roadAccess==null)return false;
        if(current(level,state,job))refreshBackfill(level,state,job);
        var a=job.roadAccess;if(a.carrier==null){a.carrier=worker.id;changed(level,state);}
        if(!a.carrier.equals(worker.id)||a.uncertain)return true;
        var toolingSource=CityRepairProcurement.supplier(level,state,job.facility);
        if(MunicipalToolProduction.requested(level,state,job,toolingSource,worker)){
            if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
            if(worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(toolingSource.id())){
                worker.routine=Routine.WORKING;MunicipalToolProduction.work(level,state,job,toolingSource,worker);
            }else if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,toolingSource.id());}
            return true;
        }
        if(!a.placed&&a.tool==null&&job.repairCargo==null)return false; // Original raw production still needs its actual stock tool.
        if(MunicipalRoadCoverSupply.duty(level,state,job,worker))return true;
        if(!a.backfilled()&&a.placed){
            // The target material is already settled. Keep the same worker
            // on actual backfill instead of collecting a second replacement.
            if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
            if(worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(job.facility))worker.routine=Routine.WORKING;
            else if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,job.facility);}
            return true;
        }
        if(!a.backfilled()&&a.tool!=null)return false;
        var source=CityRepairProcurement.supplier(level,state,job.facility);if(source==null)return true;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(source.id())){
            worker.routine=Routine.WORKING;var body=CityLifeService.transitBody(level,worker.id);var property=state.property(source.id());
            var stock=MunicipalRepairSupply.storage(level,state,source);
            if(body==null||property==null||stock==null)return true;
            if(a.backfilled())finish(level,state,job,worker);
            else if(a.tool==null){
                var lease=MunicipalRoadTool.issue(level,stock,body,state.infrastructureFingerprint(),source.id(),property.version(),
                        ()->current(level,state,job)&&MunicipalRepairSupply.storage(level,state,source)==stock);
                if(lease.isPresent()){
                    a.tool=lease.get();body.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job.id);changed(level,state);
                }
            }
            return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    static boolean navigate(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body){
        var a=job.roadAccess;if(a==null||!current(level,state,job)||!worker.id.equals(a.carrier))return false;
        var toolingSource=CityRepairProcurement.supplier(level,state,job.facility);
        var tooling=toolingSource==null?null:MunicipalToolProduction.approach(level,state,job,toolingSource,worker);
        if(tooling!=null)return CityRepairCrew.navigate(level,worker,body,toolingSource,tooling);
        if(MunicipalRoadCoverSupply.atSource(level,state,job,worker,body))return true;
        if(!a.placed&&a.tool==null||a.backfilled()){
            var source=CityRepairProcurement.supplier(level,state,job.facility);
            return source!=null&&worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(source.id())
                    &&CityRepairCrew.navigate(level,worker,body,source,MunicipalRepairSupply.locker(source));
        }
        if(worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(job.facility)||body(level,state,job)!=body)return false;
        BlockPos target=a.placed?pos(a.parts.get(a.parts.size()-1-a.backfill))
                :a.excavation<a.parts.size()?pos(a.parts.get(a.excavation)):MunicipalRoadRepair.point(job);
        if(attended(level,body,target)&&!protectedOrOccupied(level,target)){
            body.getNavigation().stop();body.getLookControl().setLookAt(target.getX()+.5,target.getY()+.5,target.getZ()+.5);
            if(!a.placed&&a.excavation<a.parts.size()
                    &&MunicipalRoadTool.ownership(body.getMainHandItem()).filter(a.tool::equals).isPresent()
                    &&level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    &&level.getBlockState(target).equals(CityReconstruction.restore(a.parts.get(a.excavation).before())))
                observe(level,state,job,a.excavation);
            return true;
        }
        for(int rise=-2;rise<=6;rise++)for(Direction direction:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++){
            var feet=target.relative(direction,distance).above(rise);var point=Vec3.atBottomCenterOf(feet);
            if(point.distanceToSqr(Vec3.atCenterOf(target))>36||!CityLifeService.safeSpawn(level,feet,body)
                    ||!CityRepairCrew.loadedBetween(level,feet,target))continue;
            var hit=level.clip(new ClipContext(point.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(target))continue;
            var path=body.getNavigation().createPath(feet,0);
            if(path==null||!path.canReach()||path.getEndNode()==null||!path.getEndNode().asBlockPos().equals(feet))continue;
            if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body,point)){
                body.getNavigation().stop();return true;
            }
            body.getNavigation().moveTo(path,.8);return true;
        }
        body.getNavigation().stop();return true;
    }
    private static MunicipalOrePolicy.Work observe(ServerLevel level,CityLifeState state,RepairJob job,int index){
        var all=WORK.computeIfAbsent(level,ignored->new HashMap<>());
        all.keySet().removeIf(id->!state.repairs.containsKey(id));var old=all.get(job.id);
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state==state&&old.job==job&&old.index==index?old.ticks:null,level.getGameTime());
        all.put(job.id,new Work(state,job,index,progress));return progress;
    }
    private static void excavate(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        var a=job.roadAccess;int index=a.excavation;var part=a.parts.get(index);var target=pos(part);
        if(!attended(level,body,target))return;
        var before=CityReconstruction.restore(part.before());var current=level.getBlockState(target);
        if(current.isAir()){a.excavation++;changed(level,state);return;}
        if(protectedOrOccupied(level,target)||!current.equals(before)||!part.material()||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||before.requiresCorrectToolForDrops()&&!body.getMainHandItem().isCorrectToolForDrops(before))return;
        if(!observe(level,state,job,index).complete())return;
        var drops=Block.getDrops(before,level,target,null,body,body.getMainHandItem());
        if(drops.size()!=1||MunicipalRoadCoverPolicy.actualOutput(before,drops.getFirst())==null)return;
        var actual=drops.getFirst();job.writing=true;
        try{
            try{level.setBlock(target,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
            catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native road excavation needs inspection",failure);}
            if(!level.hasChunkAt(target)){a.uncertain=true;return;}
            if(!level.getBlockState(target).isAir())return;
            a.excavation++;a.harvested|=1L<<index;a.pendingPart=index;a.pendingCount=actual.getCount();
            if(CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job)a.uncertain=true;
            if(MunicipalRoadTool.wear(level,body,a.tool)&&body.getMainHandItem().isEmpty())a.tool=null;
        }finally{job.writing=false;changed(level,state);}
        if(!a.uncertain)flush(level,state,job,body);
    }
    private static void backfill(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        var a=job.roadAccess;int index=a.parts.size()-1-a.backfill;var part=a.parts.get(index);var target=pos(part);
        if(!attended(level,body,target))return;
        var after=CityReconstruction.restore(part.after());if(after==null)return;
        if(level.getBlockState(target).equals(after)||((a.harvested&(1L<<index))==0
                &&level.getBlockState(target).equals(CityReconstruction.restore(part.before())))){
            a.backfill++;a.supplyIndex=-1;changed(level,state);return;
        }
        if(protectedOrOccupied(level,target)||!part.material()||!level.getBlockState(target).isAir()||!after.canSurvive(level,target))return;
        var owner=new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint());
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(part.item()));
        var taken=MunicipalRoadMaterial.take(body.getInventory(),owner,item,part.count());
        if(taken.isEmpty()){a.supplyIndex=index;changed(level,state);return;} // Actual missing cover remains a finite supply obligation.
        a.supplyIndex=-1;
        var actual=taken.get();job.writing=true;
        try{
            try{level.setBlock(target,after,Block.UPDATE_ALL);}
            catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native road backfill needs inspection",failure);}
            if(!level.hasChunkAt(target)){a.uncertain=true;return;}
            if(level.getBlockState(target).equals(after)){a.backfill++;actual.setCount(0);}
            else if(level.getBlockState(target).isAir()){
                a.pendingPart=index;a.pendingCount=actual.getCount();a.pendingBackfill=true;actual.setCount(0);
            }else a.uncertain=true;
            if(CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job)a.uncertain=true;
        }finally{job.writing=false;changed(level,state);}
    }
    private static boolean finish(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        var a=job.roadAccess;if(!surfaceRestored(level,a)||a.pendingCount!=0||a.coverCargo!=null||a.coverUnsettled!=null)return false;
        // The road is physically safe before the separate tool return trip.

        var source=CityRepairProcurement.supplier(level,state,job.facility);
        if(source==null||worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(source.id()))return false;
        var body=CityLifeService.transitBody(level,worker.id);var stock=MunicipalRepairSupply.storage(level,state,source);
        if(job.repairCargo!=null&&!CityRepairProcurement.returnCargo(level,state,job,worker,source))return false;
        if(body==null||stock==null||!MunicipalRoadMaterial.returnTo(level,stock,body,
                new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()),
                ()->current(level,state,job)&&MunicipalRepairSupply.storage(level,state,source)==stock))return false;
        if(a.tool!=null){
            var lease=a.tool;var property=state.property(source.id());
            if(body==null||stock==null||property==null||!lease.supplier().equals(source.id())||lease.propertyVersion()!=property.version()
                    ||!MunicipalRoadTool.returnTo(level,stock,body,lease,()->current(level,state,job)&&MunicipalRepairSupply.storage(level,state,source)==stock))return false;
            a.tool=null;
        }
        if(body.getPersistentData().hasUUID(CityLifeService.ROAD_WORK_BODY)
                &&job.id.equals(body.getPersistentData().getUUID(CityLifeService.ROAD_WORK_BODY)))
            body.getPersistentData().remove(CityLifeService.ROAD_WORK_BODY);
        job.cursor=1;job.restored=a.settledMaterial==null?0:1;
        CityRepairCrew.release(level,state,job);changed(level,state);return true;
    }
}
