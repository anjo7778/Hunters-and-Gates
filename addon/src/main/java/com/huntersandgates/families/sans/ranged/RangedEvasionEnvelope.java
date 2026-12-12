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
    /** Audited ordinary dry LivingEntity.travel only: move with current Y
     * velocity, then subtract current native gravity and apply float .98 drag.
     * Every interval encloses both observed initial motion samples and their
     * next gravity phase. Native accepted player packet poses may also remain
     * held between inputs: retain the original destination height throughout.
     * These are conservative collision/threat bounds, never player physics.
     * No lift,
     * velocity write, flight permission or ignored landing collision. */
    static List<AABB> airborne(AABB original,Vec3 delta,Vec3 velocity,Vec3 translation,int ticks,double gravity){
        if(delta==null||velocity==null||translation==null||!Double.isFinite(gravity)||gravity<=0||gravity>1||Math.abs(delta.y)>1e-8
                ||Math.abs(velocity.y)>4||Math.abs(translation.y)>4)throw new IllegalArgumentException("Bounded native airborne motion required");
        var horizontal=forecast(original,delta,velocity,translation,ticks,true);
        var result=new ArrayList<AABB>(ticks);double low=0,high=0;
        double lowV=Math.min(velocity.y,translation.y),highV=Math.max(velocity.y,translation.y);
        lowV=Math.min(lowV,(lowV-gravity)*.9800000190734863);
        highV=Math.max(highV,(highV-gravity)*.9800000190734863);
        for(var box:horizontal){
            double beforeLow=low,beforeHigh=high;low+=lowV;high+=highV;
            result.add(new AABB(box.minX,box.minY+Math.min(0,Math.min(beforeLow,low)),box.minZ,
                    box.maxX,box.maxY+Math.max(0,Math.max(beforeHigh,high)),box.maxZ));
            lowV=(lowV-gravity)*.9800000190734863;highV=(highV-gravity)*.9800000190734863;
        }
        return List.copyOf(result);
    }
}
