package com.huntersandgates.monster.intelligence;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Temporary intent using native pathfinding and speed. It never teleports or writes velocity/attributes. */
final class IntelligentMovementGoal extends Goal {
    private final Mob mob;
    private Vec3 destination;
    private long until,issued;
    private Path ownedPath;
    private boolean running;
    IntelligentMovementGoal(Mob mob) { this.mob=mob;setFlags(EnumSet.of(Flag.MOVE)); }
    void order(Vec3 destination,long now,int duration) {
        this.destination=destination;issued=now;until=now+duration;
        if(running)start();
    }
    boolean pending(long now) { return destination!=null&&now<=until; }
    @Override public boolean canUse() {
        return destination!=null&&mob.level().getGameTime()<=until&&mob.level().getGameTime()>=issued
                &&!MonsterIntelligenceRuntime.movementLocked(mob)
                &&MonsterIntelligenceRuntime.safeDestination(mob,destination);
    }
    @Override public boolean canContinueToUse() {
        return canUse()&&ownedPath!=null&&!ownedPath.isDone()&&mob.getNavigation().getPath()==ownedPath;
    }
    @Override public void start() {
        if(!canUse())return;
        if(ownedPath!=null&&mob.getNavigation().getPath()==ownedPath)mob.getNavigation().stop();
        running=true;
        ownedPath=mob.getNavigation().createPath(BlockPos.containing(destination),0);
        if(ownedPath==null||!ownedPath.canReach()) { destination=null;ownedPath=null;return; }
        mob.getNavigation().moveTo(ownedPath,1.0);
    }
    @Override public void stop() {
        if(ownedPath!=null&&mob.getNavigation().getPath()==ownedPath)mob.getNavigation().stop();
        ownedPath=null;destination=null;running=false;
    }
    void cancel() { stop(); }
}
