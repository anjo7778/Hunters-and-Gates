package com.huntersandgates.formation;

import java.util.*;

/** Shared bounded field geometry; nodes never become world blocks or individually ticking entities. */
public final class FieldLayout {
    public static final int MAXIMUM=16;
    public enum Pattern { FRONT,PILLAR,RING,STORM }
    public record Point(double x,double y,double z){
        public Point{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Non-finite field point");}
    }
    private FieldLayout(){}
    public static List<Point> offsets(Pattern pattern,int count,Point forward){
        if(count<1||count>MAXIMUM)throw new IllegalArgumentException("Field allocation exceeds its existing bounded controller budget");
        double length=Math.hypot(forward.x(),forward.z()),x=length<1e-6?0:forward.x()/length,z=length<1e-6?1:forward.z()/length;
        var result=new ArrayList<Point>(count);
        for(int i=0;i<count;i++){
            double side=0,depth=0;
            switch(pattern){
                case FRONT -> {double angle=(i-(count-1)/2.0)*Math.PI/Math.max(4,count);side=Math.sin(angle)*3;depth=Math.cos(angle)*3;}
                case PILLAR -> {side=(i-(count-1)/2.0)*1.5;}
                case RING -> {double angle=i*Math.PI*2/count;side=Math.cos(angle)*3.5;depth=Math.sin(angle)*3.5;}
                case STORM -> {int width=(int)Math.ceil(Math.sqrt(count));side=(i%width-(width-1)/2.0)*2.5;depth=2.5+(i/width)*2.5;}
            }
            result.add(new Point(-z*side+x*depth,0,x*side+z*depth));
        }
        return List.copyOf(result);
    }
    /** A manually steered corridor can expose the caster's forward lane while retaining the surrounding storm. */
    public static boolean corridor(Point relative,Point forward,double halfWidth){
        if(!Double.isFinite(halfWidth)||halfWidth<.5||halfWidth>3)throw new IllegalArgumentException("Invalid safe corridor width");
        double length=Math.hypot(forward.x(),forward.z());if(length<1e-6)return false;
        double dot=(relative.x()*forward.x()+relative.z()*forward.z())/length;
        double cross=Math.abs(relative.x()*forward.z()-relative.z()*forward.x())/length;
        return dot>=0&&cross<halfWidth;
    }
}
