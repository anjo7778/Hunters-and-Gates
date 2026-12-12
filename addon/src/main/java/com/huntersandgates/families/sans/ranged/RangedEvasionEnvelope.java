package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.*;

/** Conservative native-tick body envelopes after one maneuver. Observed
 * translation and actual native velocity can both carry the body onward;
 * a stationary destination alone is not a complete escape observation. */
final class RangedEvasionEnvelope {
    private RangedEvasionEnvelope(){}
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
