package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.Optional;

/** Shared world-space mouth ray for the server strike and the eventual client beam. */
public final class ColossusBeamGeometry {
    public static final double MAX_RANGE=48;
    private ColossusBeamGeometry(){}
    public record Vec(double x,double y,double z){
        public Vec{if(!finite(x,y,z))throw new IllegalArgumentException("Non-finite vector");}
    }
    public record Box(Vec min,Vec max){
        public Box{
            Objects.requireNonNull(min);Objects.requireNonNull(max);
            if(min.x>max.x||min.y>max.y||min.z>max.z)throw new IllegalArgumentException("Inverted bounds");
        }
    }
    public record Beam(Vec mouth,Vec end){
        public Beam{
            Objects.requireNonNull(mouth);Objects.requireNonNull(end);
            if(!(distance(mouth,end)<=MAX_RANGE+1e-6))throw new IllegalArgumentException("Beam outside range");
        }
        public double length(){return distance(mouth,end);}
        /** Unknown/unloaded geometry must supply zero; never extend a clipped beam. */
        public Beam clip(double clearDistance){
            if(!Double.isFinite(clearDistance)||clearDistance<=0)return new Beam(mouth,mouth);
            double length=length();
            if(clearDistance>=length)return this;
            double t=clearDistance/length;
            return new Beam(mouth,new Vec(mouth.x+(end.x-mouth.x)*t,mouth.y+(end.y-mouth.y)*t,mouth.z+(end.z-mouth.z)*t));
        }
        /** Centerline against actual target bounds; no damage at or beyond the blocked endpoint. */
        public boolean hits(Box box){
            if(box==null||length()<=0)return false;
            double[] start={mouth.x,mouth.y,mouth.z},delta={end.x-mouth.x,end.y-mouth.y,end.z-mouth.z};
            double[] min={box.min.x,box.min.y,box.min.z},max={box.max.x,box.max.y,box.max.z};
            double enter=0,exit=1;
            for(int i=0;i<3;i++){
                if(delta[i]==0){if(start[i]<min[i]||start[i]>max[i])return false;continue;}
                double a=(min[i]-start[i])/delta[i],b=(max[i]-start[i])/delta[i];
                enter=Math.max(enter,Math.min(a,b));exit=Math.min(exit,Math.max(a,b));
                if(enter>exit)return false;
            }
            return enter<1&&exit>=0;
        }
    }
    /** Aim is fixed at strike preparation, from the animated mouth, not the owner's eyes. */
    public static Optional<Beam> aim(Vec mouth,Vec target,double range){
        if(mouth==null||target==null||!Double.isFinite(range)||range<=0||range>MAX_RANGE)return Optional.empty();
        double dx=target.x-mouth.x,dy=target.y-mouth.y,dz=target.z-mouth.z;
        double length=Math.hypot(Math.hypot(dx,dy),dz);
        if(!Double.isFinite(length)||length<1e-9)return Optional.empty();
        double x=mouth.x+(dx/length)*range,y=mouth.y+(dy/length)*range,z=mouth.z+(dz/length)*range;
        if(!finite(x,y,z))return Optional.empty();
        Vec end=new Vec(x,y,z);
        if(distance(mouth,end)<=0||distance(mouth,end)>MAX_RANGE+1e-6)return Optional.empty();
        return Optional.of(new Beam(mouth,end));
    }
    private static double distance(Vec a,Vec b){return Math.hypot(Math.hypot(b.x-a.x,b.y-a.y),b.z-a.z);}
    private static boolean finite(double... values){for(double v:values)if(!Double.isFinite(v))return false;return true;}
}
