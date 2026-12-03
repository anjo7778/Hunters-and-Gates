package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.util.ArrayList;
import java.util.List;

/** Actual blade-base/tip sample ribbon, independent of any animation library. */
public final class WeaponSweepMesh {
    private WeaponSweepMesh(){}
    public record Sample(Point base,Point tip,double age,boolean connectsFromPrevious){}
    public record Segment(EffectMesh.Quad quad,float uOld,float uNew,double opacityOld,double opacityNew){}
    private static final double MAX_LENGTH_SQUARED=16;
    public static List<Segment> build(List<Sample> samples,double lifetime,VisualQuality quality){
        if(samples==null||samples.size()<2||samples.size()>TrailMesh.MAX_SAMPLES||quality==null
                ||!Double.isFinite(lifetime)||lifetime<=0||lifetime>100)return List.of();
        int n=samples.size();
        for(int i=0;i<n;i++){
            Sample s=samples.get(i);
            if(s==null||s.base()==null||s.tip()==null||!s.base().valid()||!s.tip().valid()
                    ||!Double.isFinite(s.age())||s.age()<0||i>0&&samples.get(i-1).age()<s.age())return List.of();
            double length=s.tip().sub(s.base()).lengthSquared();
            if(length<1e-8||length>MAX_LENGTH_SQUARED)return List.of();
        }
        int first=n-1;
        while(first>0&&n-1-first<quality.trailSegments()){
            var newer=samples.get(first);var older=samples.get(first-1);
            if(!newer.connectsFromPrevious()||older.age()>=lifetime
                    ||newer.base().sub(older.base()).lengthSquared()>MAX_LENGTH_SQUARED
                    ||newer.tip().sub(older.tip()).lengthSquared()>MAX_LENGTH_SQUARED)break;
            first--;
        }
        int count=n-1-first;
        if(count==0)return List.of();
        List<Segment> segments=new ArrayList<>(count);
        for(int i=first;i<n-1;i++){
            var old=samples.get(i);var next=samples.get(i+1);
            Point a=old.base(),b=next.base(),c=next.tip(),d=old.tip();
            // Supports a stationary grip with a moving tip. Skip a fully stationary blade.
            Point normal=b.sub(a).cross(c.sub(a)).add(c.sub(a).cross(d.sub(a))).unit();
            if(normal.lengthSquared()<.5)continue;
            segments.add(new Segment(new EffectMesh.Quad(a,b,c,d,normal),
                    (float)(i-first)/count,(float)(i+1-first)/count,
                    EffectMotion.trailFade(old.age(),lifetime),EffectMotion.trailFade(next.age(),lifetime)));
        }
        return List.copyOf(segments);
    }
}
