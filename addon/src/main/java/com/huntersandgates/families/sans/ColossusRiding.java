package com.huntersandgates.families.sans;

/** Convert native rider input into a bounded intent, never a client-supplied position. */
public final class ColossusRiding {
    private ColossusRiding(){}
    public static ColossusMotion.Step direction(double yaw,double pitch,double forward,double strafe){
        if(!Double.isFinite(yaw)||!Double.isFinite(pitch)||!Double.isFinite(forward)||!Double.isFinite(strafe))
            return ColossusMotion.Step.ZERO;
        yaw=Math.toRadians(yaw%360);pitch=Math.toRadians(Math.max(-65,Math.min(65,pitch)));
        forward=Math.max(-1,Math.min(1,forward));strafe=Math.max(-1,Math.min(1,strafe));
        double x=-Math.sin(yaw)*Math.cos(pitch)*forward+Math.cos(yaw)*strafe;
        double y=-Math.sin(pitch)*forward;
        double z=Math.cos(yaw)*Math.cos(pitch)*forward+Math.sin(yaw)*strafe;
        double scale=1/Math.max(1,Math.hypot(Math.hypot(x,y),z));
        return new ColossusMotion.Step(x*scale,y*scale,z*scale);
    }
}
