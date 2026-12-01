package com.huntersandgates.appearance;

import java.util.ArrayList;
import java.util.List;

/**
 * Small deterministic geometry kernel independent of Minecraft.
 * All points are in the caller's local rendering coordinate system.
 * Never extrapolates the longitudinal beam past its supplied endpoints.
 */
public final class EffectMesh {
    private EffectMesh() {}

    public record Point(double x, double y, double z) {
        public static final Point ZERO = new Point(0,0,0);
        public Point add(Point b) { return new Point(x+b.x,y+b.y,z+b.z); }
        public Point sub(Point b) { return new Point(x-b.x,y-b.y,z-b.z); }
        public Point scale(double s) { return new Point(x*s,y*s,z*s); }
        public double dot(Point b) { return x*b.x+y*b.y+z*b.z; }
        public Point cross(Point b) { return new Point(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x); }
        public double lengthSquared() { return dot(this); }
        public Point unit() {
            double len=Math.sqrt(lengthSquared());
            return len>1e-8 && Double.isFinite(len) ? scale(1/len) : ZERO;
        }
        boolean valid() {
            return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
                    && Math.abs(x)<=1000000&&Math.abs(y)<=1000000&&Math.abs(z)<=1000000;
        }
    }

    /** Corner order corresponds to UV (0,0), (1,0), (1,1), (0,1). */
    public record Quad(Point a,Point b,Point c,Point d,Point normal) {
        public List<Point> corners() { return List.of(a,b,c,d); }
    }

    public static List<Quad> beam(Point start,Point end,Point observer,double radius,int planes) {
        if (start==null||end==null||observer==null||!start.valid()||!end.valid()||!observer.valid()
                || !Double.isFinite(radius)||radius<=0||radius>8||planes<1||planes>4) return List.of();
        Point delta=end.sub(start);
        double len2=delta.lengthSquared();
        if (len2<1e-12||len2>256*256) return List.of();
        Point axis=delta.unit(), mid=start.add(end).scale(.5);
        Point side=axis.cross(observer.sub(mid)).unit();
        if (side.lengthSquared()<.5) {
            side=axis.cross(Math.abs(axis.y())<.9?new Point(0,1,0):new Point(1,0,0)).unit();
        }
        Point other=axis.cross(side).unit();
        List<Quad> result=new ArrayList<>(planes);
        for (int i=0;i<planes;i++) {
            double angle=Math.PI*i/planes;
            Point offset=side.scale(Math.cos(angle)).add(other.scale(Math.sin(angle))).scale(radius);
            Point normal=axis.cross(offset).unit();
            result.add(new Quad(start.sub(offset),end.sub(offset),end.add(offset),start.add(offset),normal));
        }
        return List.copyOf(result);
    }

    public static List<Quad> billboard(Point center,Point right,Point up,double halfWidth,double halfHeight) {
        if (center==null||right==null||up==null||!center.valid()||!right.valid()||!up.valid()
                ||!Double.isFinite(halfWidth)||!Double.isFinite(halfHeight)
                ||halfWidth<=0||halfHeight<=0||halfWidth>8||halfHeight>8) return List.of();
        Point r=right.unit(), u=up.sub(r.scale(up.dot(r))).unit();
        if(r.lengthSquared()<.5||u.lengthSquared()<.5)return List.of();
        Point normal=r.cross(u).unit();
        Point x=r.scale(halfWidth), y=u.scale(halfHeight);
        return List.of(new Quad(center.sub(x).add(y),center.add(x).add(y),
                center.add(x).sub(y),center.sub(x).sub(y),normal.scale(-1)));
    }
}
