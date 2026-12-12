package com.huntersandgates.families.sans.ranged;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pure conservative checks, never a permit, receipt or evidence producer.
 * The private owner must first bind actual paid movement and a fired original
 * hazard with the native clipped trajectory. */
public final class RangedJudgmentEvasionRules {
    public static final int FORECAST_TICKS=4,VERIFY_TICKS=2;
    private RangedJudgmentEvasionRules(){}
    public static boolean firingWindow(int moved,int attacked){return moved>=0&&attacked>=moved&&(long)attacked-moved<=FORECAST_TICKS;}
    public static boolean verificationWindow(int attacked,int verified){return attacked>=0&&verified>attacked&&(long)verified-attacked<=VERIFY_TICKS;}
    public static boolean noLoss(float health,float absorption,float currentHealth,float currentAbsorption){
        return Float.isFinite(health)&&health>0&&Float.isFinite(absorption)&&absorption>=0
                &&Float.isFinite(currentHealth)&&currentHealth>=health&&Float.isFinite(currentAbsorption)&&currentAbsorption>=absorption;
    }
    /** Both the paid arrival and the real later body must miss. A subsequent
     * unrelated displacement cannot convert an ineffective paid step into
     * evidence, and an immune/blocked intersecting hit is never an evasion. */
    public static boolean actualMiss(Vec3 from,Vec3 to,double width,AABB before,AABB paidArrival,AABB current){
        return finite(from)&&finite(to)&&from.distanceToSqr(to)<=128*128&&Double.isFinite(width)&&width>0&&width<=4
                &&body(before)&&body(paidArrival)&&body(current)
                &&RangedBeamGeometry.intersects(from,to,width,before)
                &&!RangedBeamGeometry.intersects(from,to,width,paidArrival)
                &&!RangedBeamGeometry.intersects(from,to,width,current);
    }
    private static boolean finite(Vec3 value){return value!=null&&Double.isFinite(value.lengthSqr());}
    private static boolean body(AABB value){return value!=null&&finite(new Vec3(value.minX,value.minY,value.minZ))
            &&finite(new Vec3(value.maxX,value.maxY,value.maxZ))&&value.getXsize()>0&&value.getYsize()>0&&value.getZsize()>0
            &&value.getXsize()<=8&&value.getYsize()<=8&&value.getZsize()<=8;}
}
