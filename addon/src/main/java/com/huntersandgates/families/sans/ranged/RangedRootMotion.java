package com.huntersandgates.families.sans.ranged;
import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Original sampled movement-curve arc lengths. A turning native lunge may
 * travel along several directions; net displacement is not a safe bound. */
final class RangedRootMotion {
    private RangedRootMotion(){}
    static List<Double> reach(List<Vec3> coordinates){
        if(coordinates==null||coordinates.size()<2||coordinates.size()>9||coordinates.stream().anyMatch(p->p==null||!Double.isFinite(p.lengthSqr())))
            throw new IllegalArgumentException("One to eight finite original native movement intervals required");
        var result=new ArrayList<Double>();double distance=0;
        for(int i=1;i<coordinates.size();i++){
            distance+=coordinates.get(i).distanceTo(coordinates.get(i-1));
            if(!Double.isFinite(distance)||distance>8)throw new IllegalArgumentException("Unsupported native root travel");
            result.add(distance);
        }
        return List.copyOf(result);
    }
}
