package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.function.Predicate;

/** Loaded-volume flight step selection, independent of Minecraft pathfinding and client input. */
public final class ColossusMotion {
    private ColossusMotion(){}
    public record Step(double x,double y,double z){
        public static final Step ZERO=new Step(0,0,0);
        public Step{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Non-finite movement");}
        public double length(){return Math.hypot(Math.hypot(x,y),z);}
    }
    /** Direct motion first, then limited horizontal/vertical and lateral detours. No teleport. */
    public static Step choose(Step goal,double speed,boolean vertical,Predicate<Step> clear){
        Objects.requireNonNull(goal);Objects.requireNonNull(clear);
        if(!Double.isFinite(speed)||speed<=0||speed>.6)return Step.ZERO;
        double x=goal.x,y=vertical?goal.y:0,z=goal.z;
        double length=Math.hypot(Math.hypot(x,y),z);
        if(!Double.isFinite(length)||length<1e-6)return Step.ZERO;
        Step direct=bounded(x,y,z,speed);
        if(clear.test(direct))return direct;
        if(vertical){
            Step horizontal=bounded(x,0,z,speed);
            if(horizontal.length()>0&&clear.test(horizontal))return horizontal;
            Step altitude=bounded(0,y,0,speed);
            if(altitude.length()>0&&clear.test(altitude))return altitude;
            // An obstacle may be avoided by climbing, but never by moving blindly into terrain.
            Step climb=bounded(0,speed,0,speed);
            if(y>=0&&clear.test(climb))return climb;
        }
        Step left=bounded(x-z,0,z+x,speed),right=bounded(x+z,0,z-x,speed);
        if(left.length()>0&&clear.test(left))return left;
        if(right.length()>0&&clear.test(right))return right;
        return Step.ZERO;
    }
    private static Step bounded(double x,double y,double z,double speed){
        double length=Math.hypot(Math.hypot(x,y),z);
        if(length<1e-6||!Double.isFinite(length))return Step.ZERO;
        double ratio=Math.min(1,speed/length);
        return new Step(x*ratio,y*ratio,z*ratio);
    }
}
