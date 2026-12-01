package com.huntersandgates.families.sans;

/** Presentation basis for the licensed skull's local -Z muzzle direction.
 * Input is the synchronized server ray, not body rotation or an independently selected target. */
public final class SansAim {
    private SansAim() {}
    public record Rotation(float yawDegrees,float pitchDegrees) {}
    public static Rotation rotation(double x,double y,double z) {
        double squared=x*x+y*y+z*z;
        if(!Double.isFinite(squared)||squared<1.0e-12)return new Rotation(180,0);
        double horizontal=Math.sqrt(x*x+z*z);
        return new Rotation((float)(180+Math.toDegrees(Math.atan2(x,z))),
                (float)Math.toDegrees(Math.atan2(y,horizontal)));
    }
}
