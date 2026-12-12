package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Committed deliberate gravity workload, never a native effect permission. */
public record RangedGravityProgram(RangedPreferences.GravityAction action,List<Target> targets,Vec3 center,Vec3 direction,
        int chargeTicks,int durationTicks,double selectedRawOutput,int nativeEntryPrice) {
    public record Target(UUID id,double observedMass,double opposingSoul,double nativeResistance){
        public Target {if(id==null||!Double.isFinite(observedMass)||observedMass<=0||observedMass>512||!Double.isFinite(opposingSoul)||opposingSoul<0
                ||!Double.isFinite(nativeResistance)||nativeResistance<0||nativeResistance>1)throw new IllegalArgumentException("Finite actual native body/resistance required");}
    }
    public RangedGravityProgram {
        if(action==null||targets==null||targets.isEmpty()||targets.size()>16||!point(center)||!point(direction)||direction.lengthSqr()<.99||direction.lengthSqr()>1.01
                ||chargeTicks<4||chargeTicks>20||durationTicks<4||durationTicks>200||!Double.isFinite(selectedRawOutput)||selectedRawOutput<0||nativeEntryPrice<1)
            throw new IllegalArgumentException("Bounded actually priced gravity plan required");
        targets=List.copyOf(targets);if(targets.stream().map(Target::id).distinct().count()!=targets.size())throw new IllegalArgumentException("Duplicate original body");
    }
    private static boolean point(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr());}
    public float damagePerOriginalTarget(){return action==RangedPreferences.GravityAction.CRUSH?(float)Math.min(Float.MAX_VALUE,com.huntersandgates.progression.UncappedStatChannels.legacyMagic(6,selectedRawOutput)):0;}
    public double totalNativeDamage(){return (double)damagePerOriginalTarget()*targets.size();}
    /** A large or resistant opponent needs real soul output. The native
     * shared control window independently resists/shortens admission too. */
    public double acceleration(Target target){
        if(target==null||targets.stream().noneMatch(t->t==target))throw new IllegalArgumentException("Exact original gravity workload required");
        double soul=selectedRawOutput/(selectedRawOutput+20+target.opposingSoul());
        double mass=1/Math.sqrt(Math.max(1,target.observedMass()));
        return .4*soul*mass*(1-target.nativeResistance());
    }
    /** Current positions decide only the force toward this committed center;
     * they never retarget to another body or move the field after payment. */
    public Vec3 impulse(Target target,Vec3 actualPosition,int nativeAge){
        if(!point(actualPosition)||nativeAge<chargeTicks||nativeAge>=chargeTicks+durationTicks)return Vec3.ZERO;
        double force=acceleration(target);if(force<=0)return Vec3.ZERO;
        return switch(action){
            case WELL->{var toward=center.subtract(actualPosition);yield toward.lengthSqr()<.09?Vec3.ZERO:toward.normalize().scale(Math.min(force,toward.length()*.15));}
            case REPULSION->{var away=actualPosition.subtract(center);yield away.lengthSqr()<1e-8?direction.scale(force*2):away.normalize().scale(force*2);}
            case GRIP->direction.scale(force);
            case CRUSH->new Vec3(0,nativeAge-chargeTicks<Math.max(4,durationTicks/3)?force:Math.max(-.8,-force*2),0);
        };
    }
}
