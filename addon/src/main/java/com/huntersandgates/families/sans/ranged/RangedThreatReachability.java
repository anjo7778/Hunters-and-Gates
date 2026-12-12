package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.*;

/** Analytic broad phase only. A supported attack can be omitted from expensive world
 * traces ONLY if its entire original unclipped forecast misses a superset of
 * EVERY current legal evasion envelope. No destination, visibility, movement,
 * funding or immunity is granted; uncertain inputs retain the original work. */
final class RangedThreatReachability {
    private RangedThreatReachability(){}
    private static boolean finite(AABB box){return box!=null&&Double.isFinite(box.minX)&&Double.isFinite(box.minY)&&Double.isFinite(box.minZ)
            &&Double.isFinite(box.maxX)&&Double.isFinite(box.maxY)&&Double.isFinite(box.maxZ)
            &&box.getXsize()>0&&box.getYsize()>0&&box.getZsize()>0&&box.getXsize()<=272&&box.getYsize()<=272&&box.getZsize()<=272;}
    static List<AABB> possibleBodies(AABB body,Vec3 velocity,Vec3 translation,boolean grounded,double gravity,double reach){
        if(!finite(body)||velocity==null||translation==null||!Double.isFinite(gravity)||!Double.isFinite(reach)||reach<1.25||reach>8)return List.of();
        try{
            var original=grounded?RangedEvasionEnvelope.forecast(body,Vec3.ZERO,velocity,translation,4,false)
                    :RangedEvasionEnvelope.airborne(body,Vec3.ZERO,velocity,translation,4,gravity);
            return original.stream().map(box->box.inflate(reach,0,reach)).toList();
        }catch(IllegalArgumentException invalid){return List.of();}
    }
    static boolean couldReach(List<AABB> bodies,Vec3 position,Vec3 velocity,double width,boolean noGravity){
        if(bodies==null||bodies.size()!=4||bodies.stream().anyMatch(b->!finite(b))||position==null||velocity==null||!Double.isFinite(position.lengthSqr())
                ||!Double.isFinite(velocity.lengthSqr())||velocity.lengthSqr()>256||!Double.isFinite(width)||width<=0)return true;
        try{
            var from=position;var motion=velocity;
            for(int after=1;after<=4;after++){
                var to=from.add(motion);var segment=new RangedThreatTrajectory.Segment(after,from,to,Math.min(4,Math.max(1,width)+after*.15));
                if(bodies.get(after-1)==null||segment.intersects(bodies.get(after-1)))return true;
                from=to;motion=motion.scale(.99).add(0,noGravity?0:-.05,0);
            }
            return false;
        }catch(IllegalArgumentException invalid){return true;}
    }
    /** Only the original four-tick native melee volumes are supported here.
     * Test every attack tick against the corresponding superset of ALL escape
     * bodies, not just the current body or a selected destination. Unknown or
     * longer animated forecasts keep their original world checks. */
    static boolean couldReachMelee(List<AABB> bodies,RangedThreatTrajectory attack){
        if(bodies==null||bodies.size()!=4||bodies.stream().anyMatch(b->!finite(b))||attack==null)return true;
        for(var segment:attack.segments()){
            if(segment.afterTicks()>4||segment.nativeVolume().isEmpty())return true;
            if(segment.intersects(bodies.get(segment.afterTicks()-1)))return true;
        }
        return false;
    }
}
