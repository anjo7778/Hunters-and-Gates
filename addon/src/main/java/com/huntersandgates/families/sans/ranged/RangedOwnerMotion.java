package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Original physical position samples, not an input/cast or future movement
 * authority. A velocity set against a wall is not actual body translation. */
final class RangedOwnerMotion {
    private int tick=-1;private Vec3 previous,current;
    private static boolean point(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr());}
    Optional<Vec3> observe(int now,Vec3 position){
        if(now<0||now<tick||!point(position))throw new IllegalArgumentException("Current finite original native body required");
        if(tick<0||now-tick>1){previous=null;current=position;tick=now;return Optional.empty();}
        if(now>tick){previous=current;tick=now;}
        current=position;return previous==null?Optional.empty():Optional.of(current.subtract(previous));
    }
    /** Called only by the coordinator after its genuine funded source moved
     * the original body. Remove that known correction from the observation,
     * without changing actual velocity, player input or any native guard. */
    void paidCorrection(int now,Vec3 origin,Vec3 destination){
        observe(now,origin);if(!point(destination))throw new IllegalArgumentException("Finite actual destination required");
        var delta=destination.subtract(origin);if(previous!=null)previous=previous.add(delta);current=destination;
    }
}
