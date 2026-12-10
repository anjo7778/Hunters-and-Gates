package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.*;

/** Conservative observed geometry, never proof of a future hit or permission
 * to dodge. Time-indexed routes must escape every jointly observed segment. */
public record RangedThreatTrajectory(UUID originalSource,List<Segment> segments) {
    public record Segment(int afterTicks,Vec3 from,Vec3 to,double width){
        public Segment {if(afterTicks<1||afterTicks>8||!point(from)||!point(to)||from.distanceToSqr(to)>128*128||!Double.isFinite(width)||width<=0||width>4)throw new IllegalArgumentException("Bounded observed trajectory required");}
        public boolean intersects(AABB body){return RangedBeamGeometry.intersects(from,to,width,body);}
    }
    public RangedThreatTrajectory {
        if(originalSource==null||segments==null||segments.isEmpty()||segments.size()>8)throw new IllegalArgumentException("Finite observed native trajectory required");
        segments=List.copyOf(segments);int prior=0;for(var segment:segments){if(segment==null||segment.afterTicks()<=prior)throw new IllegalArgumentException("Ordered native forecast ticks required");prior=segment.afterTicks();}
    }
    private static boolean point(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr());}
    public boolean threatensStationary(AABB currentBody){return segments.stream().anyMatch(s->s.intersects(currentBody));}
    /** Route supplies actual native tick envelopes, including movement between
     * waypoints. Merely checking a final destination cannot prove escape. */
    public static boolean avoidsAll(List<RangedThreatTrajectory> observed,List<AABB> sweptNativeTickBodies){
        if(observed==null||observed.isEmpty()||observed.size()>32||sweptNativeTickBodies==null||sweptNativeTickBodies.isEmpty()||sweptNativeTickBodies.size()>8)return false;
        for(var threat:observed)for(var segment:threat.segments()){
            if(segment.afterTicks()>sweptNativeTickBodies.size())return false;
            var body=sweptNativeTickBodies.get(segment.afterTicks()-1);if(body==null||segment.intersects(body))return false;
        }
        return true;
    }
}
