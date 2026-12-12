package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;

/** One read-only current-tick eight-rod emitter query. Candidates are neither
 * complete collision clearance, visibility, targeting nor paid damage rights.
 * Controller still checks each exact clipped capsule and original native hit. */
final class RangedBoneSpatialBatch {
    record Result(RangedNativeEntities.Denial denial,List<Entity> candidates,boolean complete,int rootInspected,int partsInspected){
        Result{candidates=List.copyOf(candidates);}
    }
    private RangedBoneSpatialBatch(){}
    private static Result denied(RangedNativeEntities.Denial reason){return new Result(reason,List.of(),false,0,0);}
    private static boolean bounded(AABB box){
        return box!=null&&Double.isFinite(box.minX)&&Double.isFinite(box.minY)&&Double.isFinite(box.minZ)
                &&Double.isFinite(box.maxX)&&Double.isFinite(box.maxY)&&Double.isFinite(box.maxZ)
                &&box.getXsize()>=0&&box.getXsize()<=8&&box.getYsize()>=0&&box.getYsize()<=8&&box.getZsize()>=0&&box.getZsize()<=8;
    }
    static Result collect(LivingEntity owner,List<AABB> clippedFootprints,List<LivingEntity> originalBodies){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||!owner.isAlive()||owner.isRemoved()
                ||clippedFootprints==null||clippedFootprints.isEmpty()||clippedFootprints.size()>8||originalBodies==null||originalBodies.size()>8)
            return denied(RangedNativeEntities.Denial.BAD_CONTEXT);
        AABB union=null;
        for(var footprint:clippedFootprints){if(!bounded(footprint))return denied(RangedNativeEntities.Denial.BAD_CONTEXT);union=union==null?footprint:union.minmax(footprint);}
        if(!RangedWorldWorkBudget.tryUse(owner,union,clippedFootprints.size()+originalBodies.size()*2))return denied(RangedNativeEntities.Denial.WORK_BUDGET);
        var queried=RangedNativeEntities.query(owner,union,128);
        if(queried.denial()!=RangedNativeEntities.Denial.NONE)return denied(queried.denial());
        var bodies=new ArrayList<Entity>(128);var seen=Collections.newSetFromMap(new IdentityHashMap<Entity,Boolean>());
        // A dense incidental crowd must not evict the source's already
        // observed original body. Still only current native identities inside
        // this group's actual broad phase; no UUID-only replacement or grant.
        for(var original:originalBodies)if(original!=null&&original!=owner&&original.level()==level&&original.isAlive()&&!original.isRemoved()
                &&level.getEntity(original.getUUID())==original&&original.getBoundingBox().intersects(union)&&seen.add(original))bodies.add(original);
        for(var body:queried.entities())if(bodies.size()<128&&seen.add(body))bodies.add(body);
        return new Result(RangedNativeEntities.Denial.NONE,bodies,queried.complete()&&queried.entities().stream().allMatch(seen::contains),queried.rootInspected(),queried.partsInspected());
    }
}
