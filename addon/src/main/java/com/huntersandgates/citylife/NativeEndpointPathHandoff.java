package com.huntersandgates.citylife;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Path;

/** Actual original Path identity and retirement only. Kept apart from the
 * hunter travel owner so ordinary value tests do not load optional Hunter
 * entity/runtime classes. Native movement/physics checks remain separate. */
record NativeEndpointPathHandoff(Path path,BlockPos target,long tick){
    static final int MAX_TICKS=10;
    NativeEndpointPathHandoff{
        if(!exact(path,target)||path.isDone())throw new IllegalArgumentException("Require a genuine unfinished exact native endpoint path");
        target=target.immutable();
    }
    static boolean exact(Path path,BlockPos target){
        return path!=null&&target!=null&&path.canReach()&&path.getTarget().equals(target)
                &&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(target);
    }
    boolean completed(BlockPos requested,long now){
        long elapsed=now-tick;
        return target.equals(requested)&&now>tick&&elapsed>0&&elapsed<=MAX_TICKS&&exact(path,requested)&&path.isDone();
    }
}
