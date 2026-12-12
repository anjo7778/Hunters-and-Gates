package com.huntersandgates.families.sans.ranged;

import net.minecraft.world.phys.Vec3;

/** Passive close warning geometry only. The caller must still observe
 * a real unobscured projectile or hostile's audited native preparation. No identity reveal,
 * damage, learned skill, paid awakened Eye or native evasion right is created. */
final class RangedEyePerception {
    private RangedEyePerception(){}
    static double closeRange(double actualPerception){
        if(!Double.isFinite(actualPerception)||actualPerception<0)throw new IllegalArgumentException("Actual finite native Perception required");
        return Math.min(4,3+.125*Math.sqrt(actualPerception));
    }
    static boolean meleeWarning(Vec3 toward,Vec3 actualLook,double actualPerception,double visualReach,boolean silent){
        return closeWarning(toward,actualLook,actualPerception,visualReach,silent);
    }
    static boolean projectileWarning(Vec3 toward,Vec3 actualLook,double actualPerception,double visualReach,boolean silent){
        return closeWarning(toward,actualLook,actualPerception,visualReach,silent);
    }
    static boolean awakenedWarning(Vec3 toward,Vec3 actualLook,double actualPerception,double visualReach,boolean silent,boolean actualPaidEye){
        if(closeWarning(toward,actualLook,actualPerception,visualReach,silent))return true;
        // The caller still needs its original native current body, hostility,
        // invisibility/physics, LOS, preparation and bounded work checks.
        // Silence counters the additional rear channel. No range extension.
        return actualPaidEye&&!silent&&toward!=null&&actualLook!=null&&Double.isFinite(toward.lengthSqr())&&Double.isFinite(actualLook.lengthSqr())
                &&actualLook.lengthSqr()>=.99&&actualLook.lengthSqr()<=1.01&&Double.isFinite(actualPerception)&&actualPerception>=0
                &&Double.isFinite(visualReach)&&visualReach>=1&&visualReach<=48&&toward.lengthSqr()<=visualReach*visualReach;
    }
    private static boolean closeWarning(Vec3 toward,Vec3 actualLook,double actualPerception,double visualReach,boolean silent){
        if(toward==null||actualLook==null||!Double.isFinite(toward.lengthSqr())||!Double.isFinite(actualLook.lengthSqr())
                ||actualLook.lengthSqr()<.99||actualLook.lengthSqr()>1.01||!Double.isFinite(actualPerception)||actualPerception<0
                ||!Double.isFinite(visualReach)||visualReach<1||visualReach>48||toward.lengthSqr()>visualReach*visualReach)return false;
        if(toward.lengthSqr()<=1e-6||toward.normalize().dot(actualLook)>=.25)return true;
        // A small baseline warning, growing with actual native Perception.
        // Silence counters this close channel; ordinary visual sensing is
        // unchanged. This never extends the caller's original sight reach.
        double close=Math.min(visualReach,closeRange(actualPerception));
        return !silent&&toward.lengthSqr()<=close*close;
    }
}
