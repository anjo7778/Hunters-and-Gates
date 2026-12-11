package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.*;

/** Conservative native-tick body envelopes after one maneuver. Observed
 * translation and actual native velocity can both carry the body onward;
 * a stationary destination alone is not a complete escape observation. */
final class RangedEvasionEnvelope {
    private RangedEvasionEnvelope(){}
    /** Collision/hazard coverage ONLY. Retain original maximal boxes rather
     * than inventing a larger union. Every timed threat and every original
     * floor-support check must still run independently. */
    static List<AABB> collisionCover(List<AABB> envelopes){
        if(envelopes==null||envelopes.isEmpty()||envelopes.size()>8)throw new IllegalArgumentException("One to eight original envelopes required");
        var unique=new ArrayList<>(new LinkedHashSet<>(envelopes));
        for(var box:unique)if(box==null||!Double.isFinite(box.minX)||!Double.isFinite(box.minY)||!Double.isFinite(box.minZ)
                ||!Double.isFinite(box.maxX)||!Double.isFinite(box.maxY)||!Double.isFinite(box.maxZ)
                ||box.getXsize()<=0||box.getYsize()<=0||box.getZsize()<=0)throw new IllegalArgumentException("Finite original body boxes required");
        var cover=new ArrayList<AABB>();
        for(int index=0;index<unique.size();index++){
            var box=unique.get(index);
            boolean contained=false;
            for(int candidate=0;candidate<unique.size();candidate++){
                if(candidate==index)continue;var other=unique.get(candidate);
                // Numerically equal geometry (including signed zero) keeps
                // its first original box; equivalent boxes cannot erase one
                // another and accidentally leave no collision validation.
                if(encloses(other,box)&&(!encloses(box,other)||candidate<index)){contained=true;break;}
            }
            if(!contained)cover.add(box);
        }
        return List.copyOf(cover);
    }
    private static boolean encloses(AABB outer,AABB inner){return outer.minX<=inner.minX&&outer.minY<=inner.minY&&outer.minZ<=inner.minZ
            &&outer.maxX>=inner.maxX&&outer.maxY>=inner.maxY&&outer.maxZ>=inner.maxZ;}
    static List<AABB> forecast(AABB original,Vec3 delta,Vec3 velocity,Vec3 translation,int ticks,boolean physical){
        if(original==null||delta==null||velocity==null||translation==null||ticks<1||ticks>8
                ||!Double.isFinite(delta.lengthSqr())||!Double.isFinite(velocity.lengthSqr())||!Double.isFinite(translation.lengthSqr())
                ||velocity.horizontalDistanceSqr()>64||translation.horizontalDistanceSqr()>64)throw new IllegalArgumentException("Bounded observed native motion required");
        double minX=Math.min(0,Math.min(velocity.x,translation.x)),maxX=Math.max(0,Math.max(velocity.x,translation.x));
        double minZ=Math.min(0,Math.min(velocity.z,translation.z)),maxZ=Math.max(0,Math.max(velocity.z,translation.z));
        var destination=original.move(delta);var result=new ArrayList<AABB>(ticks);
        for(int tick=1;tick<=ticks;tick++){
            // Ground support is checked by the native route. Do not predict
            // the normal grounded downward velocity through its solid floor.
            var drift=new AABB(destination.minX+minX*tick,destination.minY,destination.minZ+minZ*tick,
                    destination.maxX+maxX*tick,destination.maxY,destination.maxZ+maxZ*tick);
            result.add(tick==1&&physical?original.minmax(drift):drift);
        }
        return List.copyOf(result);
    }
}
