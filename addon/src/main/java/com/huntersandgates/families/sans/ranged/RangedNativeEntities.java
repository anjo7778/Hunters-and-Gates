package com.huntersandgates.families.sans.ranged;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.AbortableIterationConsumer.Continuation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/** Native spatial entity storage with bounded collection and explicit
 * completeness. No world loading, targeting permission or action is granted.
 * The pinned Level convenience overload also scans multipart entities after
 * its root limit; keep that work explicit and bounded here. Staged only. */
final class RangedNativeEntities {
    enum Denial { NONE,BAD_CONTEXT,WORK_BUDGET }
    record Result(Denial denial,List<Entity> entities,boolean complete,int rootInspected,int partsInspected){
        Result { entities=List.copyOf(entities); }
    }
    private static final int MAX=128,MAX_PARTS=4096;
    private RangedNativeEntities(){}
    static Result query(LivingEntity owner,AABB bounds,int limit){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||bounds==null||limit<1||limit>MAX)return new Result(Denial.BAD_CONTEXT,List.of(),false,0,0);
        if(!RangedWorldWorkBudget.tryUse(owner,bounds,limit))return new Result(Denial.WORK_BUDGET,List.of(),false,0,0);
        var selected=new ArrayList<Entity>(limit);int[] inspected={0};
        // Count all ordinary entities, including neutral/nonliving bystanders,
        // before caller filtering. A sparse predicate cannot traverse an
        // unlimited crowd looking for128accepted hostiles/collision bodies.
        level.getEntities().get(EntityTypeTest.forClass(Entity.class),bounds,entity->{
            inspected[0]++;if(entity!=owner)selected.add(entity);
            return inspected[0]>=limit?Continuation.ABORT:Continuation.CONTINUE;
        });
        if(inspected[0]>=limit)return new Result(Denial.NONE,selected,false,inspected[0],0);
        var parts=level.getPartEntities();
        if(parts.size()>MAX_PARTS)return new Result(Denial.NONE,selected,false,inspected[0],0);
        int partCount=0;
        for(var part:parts){
            if(!RangedWorldWorkBudget.tryUse(owner,bounds,1))return new Result(Denial.WORK_BUDGET,List.of(),false,inspected[0],partCount);
            partCount++;
            if(part.getBoundingBox().intersects(bounds)&&!selected.contains(part)){
                if(selected.size()>=limit)return new Result(Denial.NONE,selected,false,inspected[0],partCount);
                selected.add(part);
            }
        }
        return new Result(Denial.NONE,selected,true,inspected[0],partCount);
    }
}
