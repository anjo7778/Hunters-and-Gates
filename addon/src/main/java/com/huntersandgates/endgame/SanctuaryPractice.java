package com.huntersandgates.endgame;

import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

/** Bounded ordered physical movement observations, not a Hunter XP or reward engine. */
public final class SanctuaryPractice {
    public static final int MAX_TICKS=1200;
    private static final double CHECKPOINT_RADIUS_SQUARED=1.75*1.75;
    private SanctuaryPractice(){}
    public static List<BlockPos> route(SanctuaryLedger.Plot plot){
        return List.of(new BlockPos(plot.x()+3,64,plot.z()-2),
            new BlockPos(plot.x()+9,64,plot.z()-2),new BlockPos(plot.x()+9,64,plot.z()+8),
            new BlockPos(plot.x()+3,64,plot.z()+8),new BlockPos(plot.x()+3,64,plot.z()-2));
    }
    public record Progress(int plot,int next,long started,long last,Vec3 previous){
        public Progress{
            if(plot<0||plot>=SanctuaryLedger.MAX_PLOTS||next<1||next>5||started<0||last<started
                ||previous==null||!finite(previous))throw new IllegalArgumentException("Invalid practice observation");
        }
        public boolean completed(){return next==5;}
        public long elapsed(){return last-started;}
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    public static Optional<Progress> start(SanctuaryLedger.Plot plot,long now,Vec3 feet){
        if(plot==null||now<0||feet==null||!finite(feet)||!plot.contains(feet.x,feet.y,feet.z)
                ||feet.distanceToSqr(Vec3.atBottomCenterOf(route(plot).getFirst()))>CHECKPOINT_RADIUS_SQUARED)return Optional.empty();
        return Optional.of(new Progress(plot.index(),1,now,now,feet));
    }
    public static Optional<Progress> observe(SanctuaryLedger.Plot plot,Progress previous,long now,Vec3 feet){
        if(plot==null||previous==null||previous.completed()||previous.plot()!=plot.index()
                ||feet==null||!finite(feet)||!plot.contains(feet.x,feet.y,feet.z)
                ||now<previous.last()||now-previous.last()>5||now-previous.started()>MAX_TICKS)return Optional.empty();
        if(now==previous.last())return previous.previous().equals(feet)?Optional.of(previous):Optional.empty();
        // No teleport/snapshot-sized jump can skip physical observations.
        if(previous.previous().distanceToSqr(feet)>16*(now-previous.last())*(now-previous.last()))return Optional.empty();
        int next=previous.next();
        if(feet.distanceToSqr(Vec3.atBottomCenterOf(route(plot).get(next)))<=CHECKPOINT_RADIUS_SQUARED)next++;
        return Optional.of(new Progress(plot.index(),next,previous.started(),now,feet));
    }
}
