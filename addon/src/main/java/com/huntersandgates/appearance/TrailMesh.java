package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * Bounded trail ribbon for a caller-supplied history of clipped/observed points.
 * Oldest to newest, ages in ticks. A break explicitly prevents a ribbon across
 * teleports, dimension changes, blocked movement, or any unobserved interval.
 */
public final class TrailMesh {
    private TrailMesh() {}
    public static final int MAX_SAMPLES=65;
    public static final double MAX_SEGMENT_LENGTH=4;
    public record Sample(Point position,double age,boolean connectsFromPrevious) {}
    public record Segment(EffectMesh.Quad quad,float uOld,float uNew,double opacityOld,double opacityNew) {}

    public static List<Segment> build(List<Sample> samples,Point observer,double radius,double lifetime,VisualQuality quality) {
        if(samples==null||samples.size()<2||samples.size()>MAX_SAMPLES||observer==null||!observer.valid()
                ||!Double.isFinite(radius)||radius<=0||radius>2||!Double.isFinite(lifetime)
                ||lifetime<=0||lifetime>100||quality==null)return List.of();
        int n=samples.size();
        for(int i=0;i<n;i++) {
            Sample s=samples.get(i);
            if(s==null||s.position()==null||!s.position().valid()||!Double.isFinite(s.age())
                    ||s.age()<0||i>0&&samples.get(i-1).age()<s.age())return List.of();
        }
        // Keep the newest contiguous region. Never bridge an explicit break,
        // even if another old segment still falls within the visual lifetime.
        int first=n-1;
        while(first>0&&n-1-first<quality.trailSegments()) {
            Sample newer=samples.get(first),older=samples.get(first-1);
            double len2=newer.position().sub(older.position()).lengthSquared();
            if(!newer.connectsFromPrevious()||len2<1e-12||len2>MAX_SEGMENT_LENGTH*MAX_SEGMENT_LENGTH
                    ||older.age()>=lifetime)break;
            first--;
        }
        if(first==n-1)return List.of();
        int count=n-first;
        Point[] sides=new Point[count];
        double[] fades=new double[count];
        float[] us=new float[count];
        double[] distances=new double[count];
        for(int i=1;i<count;i++)
            distances[i]=distances[i-1]+Math.sqrt(samples.get(first+i).position()
                    .sub(samples.get(first+i-1).position()).lengthSquared());
        double total=distances[count-1];
        for(int i=0;i<count;i++) {
            Sample sample=samples.get(first+i);
            Point pos=sample.position();
            Point before=samples.get(first+Math.max(0,i-1)).position();
            Point after=samples.get(first+Math.min(count-1,i+1)).position();
            Point tangent=after.sub(before).unit();
            if(tangent.lengthSquared()<.5)tangent=(i>0?pos.sub(before):after.sub(pos)).unit();
            Point side=tangent.cross(observer.sub(pos)).unit();
            if(side.lengthSquared()<.5)
                side=tangent.cross(Math.abs(tangent.y())<.9?new Point(0,1,0):new Point(1,0,0)).unit();
            if(i>0&&side.dot(sides[i-1])<0)side=side.scale(-1);
            fades[i]=EffectMotion.trailFade(sample.age(),lifetime);
            us[i]=(float)(distances[i]/total);
            // Shared point offsets give adjacent segments identical edge vertices.
            sides[i]=side.scale(radius*Math.max(.05,Math.sqrt(fades[i])));
        }
        List<Segment> result=new ArrayList<>(count-1);
        for(int i=0;i<count-1;i++) {
            Point a=samples.get(first+i).position(),b=samples.get(first+i+1).position();
            Point normal=b.sub(a).cross(sides[i]).unit();
            if(normal.lengthSquared()<.5)normal=b.sub(a).cross(sides[i+1]).unit();
            if(normal.lengthSquared()<.5)continue;
            result.add(new Segment(new EffectMesh.Quad(a.sub(sides[i]),b.sub(sides[i+1]),
                    b.add(sides[i+1]),a.add(sides[i]),normal),us[i],us[i+1],fades[i],fades[i+1]));
        }
        return List.copyOf(result);
    }
}
