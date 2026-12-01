package com.huntersandgates.appearance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** Pure client presentation planning; no block light, gameplay or world mutation. */
public final class PowerLightBudget {
    private PowerLightBudget(){}
    public record Point(double x,double y,double z){
        public boolean valid(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
                &&Math.abs(x)<=30_000_001&&Math.abs(y)<=30_000_001&&Math.abs(z)<=30_000_001;}
        public Point plus(Point p,double scale){return new Point(x+p.x*scale,y+p.y*scale,z+p.z*scale);}
        public double distanceSquared(Point p){
            double a=x-p.x,b=y-p.y,c=z-p.z;return a*a+b*b+c*c;
        }
    }
    public record Key(UUID source,int slot){}
    public record Light(Key key,Point position,int rgb,float radius,float brightness,int priority){
        public boolean valid(){return key!=null&&key.source()!=null&&key.slot()>=0&&key.slot()<16
                &&position!=null&&position.valid()&&rgb>0&&rgb<=0xFFFFFF
                &&Float.isFinite(radius)&&radius>0&&radius<=10
                &&Float.isFinite(brightness)&&brightness>0&&brightness<=2
                &&priority>=0&&priority<=3;}
    }
    public static int limit(VisualQuality quality){
        if(quality==null)return 0;
        return switch(quality){case LOW->0;case BALANCED->4;case HIGH->12;case CINEMATIC->24;};
    }
    public static List<Light> select(List<Light> lights,Point observer,VisualQuality quality){
        int max=limit(quality);
        if(max==0||observer==null||!observer.valid()||lights==null)return List.of();
        var seen=new HashSet<Key>();
        return lights.stream().filter(light->light!=null&&light.valid()
                        &&light.position().distanceSquared(observer)<=48*48)
                .sorted(Comparator.comparingInt(Light::priority).reversed()
                        .thenComparingDouble(light->light.position().distanceSquared(observer))
                        .thenComparing(light->light.key().source()).thenComparingInt(light->light.key().slot()))
                .filter(light->seen.add(light.key())).limit(max).toList();
    }
    /** No extrapolation beyond the synchronized beam endpoints; at most six samples. */
    public static List<Light> beam(UUID id,Point start,Point end,int rgb,float intensity,VisualQuality quality){
        if(start==null||end==null||!start.valid()||!end.valid()||id==null
                ||rgb<=0||rgb>0xFFFFFF||!Float.isFinite(intensity)||intensity<=0||intensity>1)return List.of();
        double length=Math.sqrt(start.distanceSquared(end));
        if(length<=0||length>64.0001||limit(quality)==0)return List.of();
        int count=Math.min(6,Math.max(1,(int)Math.ceil(length/6)));
        if(quality==VisualQuality.BALANCED)count=Math.min(2,count);
        var result=new ArrayList<Light>(count);
        var direction=new Point(end.x-start.x,end.y-start.y,end.z-start.z);
        for(int i=0;i<count;i++){
            // Midpoint of each interval, including the short final segment.
            var center=start.plus(direction,(i+.5)/count);
            var light=new Light(new Key(id,i),center,rgb,5f,1.1f*intensity,3);
            if(light.valid())result.add(light);
        }
        return List.copyOf(result);
    }
}
