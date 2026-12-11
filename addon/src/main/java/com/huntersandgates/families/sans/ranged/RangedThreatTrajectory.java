package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.*;

/** Conservative observed geometry, never proof of a future hit or permission
 * to dodge. Time-indexed routes must escape every jointly observed segment. */
public record RangedThreatTrajectory(UUID originalSource,List<Segment> segments) {
    public record Segment(int afterTicks,Vec3 from,Vec3 to,double width,Optional<AABB> nativeVolume){
        public Segment(int afterTicks,Vec3 from,Vec3 to,double width){this(afterTicks,from,to,width,Optional.empty());}
        public Segment {if(afterTicks<1||afterTicks>8||!point(from)||!point(to)||from.distanceToSqr(to)>128*128||!Double.isFinite(width)||width<=0||width>4||nativeVolume==null)throw new IllegalArgumentException("Bounded observed trajectory required");
            if(nativeVolume.isPresent()){var b=nativeVolume.orElseThrow();if(!point(new Vec3(b.minX,b.minY,b.minZ))||!point(new Vec3(b.maxX,b.maxY,b.maxZ))||b.getXsize()<=0||b.getYsize()<=0||b.getZsize()<=0||b.getXsize()>8||b.getYsize()>8||b.getZsize()>8)throw new IllegalArgumentException("Bounded original attack volume required");}}
        public static Segment volume(int afterTicks,AABB body){Objects.requireNonNull(body);return new Segment(afterTicks,body.getCenter(),body.getCenter(),.01,Optional.of(body));}
        /** Enclose every orientation of the observed native collider about its
         * actual animated joint pivot, including body yaw about its own axis.
         * Geometry only; this never grants an attack or defensive movement. */
        static Segment rotatingVolume(int afterTicks,List<Vec3> corners,Vec3 pivot,Vec3 bodyOrigin,double horizontalDrift){
            if(corners==null||corners.size()!=8||!point(pivot)||!point(bodyOrigin)||corners.stream().anyMatch(c->!point(c))
                    ||!Double.isFinite(horizontalDrift)||horizontalDrift<0||horizontalDrift>8)throw new IllegalArgumentException("Eight actual finite native corners required");
            double radius=corners.stream().mapToDouble(c->c.distanceTo(pivot)).max().orElseThrow();
            double horizontal=radius+Math.hypot(pivot.x-bodyOrigin.x,pivot.z-bodyOrigin.z)+horizontalDrift;
            return volume(afterTicks,new AABB(bodyOrigin.x-horizontal,pivot.y-radius,bodyOrigin.z-horizontal,
                    bodyOrigin.x+horizontal,pivot.y+radius,bodyOrigin.z+horizontal));
        }
        public boolean intersects(AABB body){return nativeVolume.isPresent()?nativeVolume.orElseThrow().intersects(body):RangedBeamGeometry.intersects(from,to,width,body);}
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
