package com.huntersandgates.monster.intelligence;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Temporary intent using native pathfinding and speed. It never teleports or writes velocity/attributes. */
final class IntelligentMovementGoal extends Goal {
    static final int SEARCH_RANGE=12, LOADED_RADIUS=SEARCH_RANGE+10;
    private final Mob mob;
    private Vec3 destination;
    private UUID searchTarget;
    private long until,issued;
    private Path ownedPath;
    private boolean running;
    private int orders,starts,pathFailures;
    private String lastStart="none";
    IntelligentMovementGoal(Mob mob) { this.mob=mob;setFlags(EnumSet.of(Flag.MOVE)); }
    void order(Vec3 destination,long now,int duration) {
        order(destination,now,duration,null);
    }
    void order(Vec3 destination,long now,int duration,UUID searchTarget) {
        this.searchTarget=searchTarget;
        this.destination=destination;issued=now;until=now+duration;orders=Math.min(Integer.MAX_VALUE-1,orders)+1;
        if(running)start();
    }
    boolean pending(long now) { return destination!=null&&now<=until; }
    @Override public boolean canUse() {
        return destination!=null&&mob.level().getGameTime()<=until&&mob.level().getGameTime()>=issued
                &&!searchTargetReacquired()
                &&!MonsterIntelligenceRuntime.movementLocked(mob)
                &&MonsterIntelligenceRuntime.safeDestination(mob,destination);
    }
    @Override public boolean canContinueToUse() {
        return canUse()&&ownedPath!=null&&!ownedPath.isDone()&&mob.getNavigation().getPath()==ownedPath;
    }
    @Override public void start() {
        if(!canUse()){lastStart="blocked_by_current_owner_or_geometry";return;}
        starts=Math.min(Integer.MAX_VALUE-1,starts)+1;
        if(ownedPath!=null&&mob.getNavigation().getPath()==ownedPath)mob.getNavigation().stop();
        running=true;
        // The explicit native search-range overload prevents a large FOLLOW_RANGE
        // from making a short intelligence step inspect or load a distant region.
        ownedPath=mob.getNavigation().createPath(BlockPos.containing(destination),0,SEARCH_RANGE);
        if(ownedPath==null||!ownedPath.canReach()) {
            lastStart=ownedPath==null?"no_native_path":"native_path_cannot_reach";
            pathFailures=Math.min(Integer.MAX_VALUE-1,pathFailures)+1;destination=null;ownedPath=null;return;
        }
        if(mob.getNavigation().moveTo(ownedPath,1.0)){lastStart="native_navigation_started";NativeAttackOutcomes.movementStarted(mob);}
        else {lastStart="native_navigation_rejected";destination=null;ownedPath=null;}
    }
    @Override public void stop() {
        if(ownedPath!=null&&mob.getNavigation().getPath()==ownedPath)mob.getNavigation().stop();
        ownedPath=null;destination=null;searchTarget=null;running=false;
    }
    private boolean searchTargetReacquired() {
        var target=mob.getTarget();
        // Search owns a remembered point only while its actual subject remains
        // unseen. Finish on genuine reacquisition without waiting for the next
        // scheduled brain decision, so ordinary native pursuit can resume.
        return searchTarget!=null&&target!=null&&searchTarget.equals(target.getUUID())
                &&MonsterIntelligenceRuntime.canSee(mob,target);
    }
    void cancel() { stop(); }
    String diagnostics() {
        return "orders="+orders+", starts="+starts+", pathFailures="+pathFailures+", last="+lastStart
                +", running="+running+", destination="+destination+", ownsNavigation="
                +(ownedPath!=null&&mob.getNavigation().getPath()==ownedPath)+", legalNow="+canUse();
    }
}
