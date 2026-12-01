package com.huntersandgates.appearance;

import java.util.List;
import java.util.Optional;
import com.huntersandgates.appearance.EffectMesh.Point;

/** Fit a bounded decorative rim to the already-rendered model, never its collision box. */
public record NativePortalFit(Point center,Point right,Point up,double halfWidth,double halfHeight,
                              double modelHalfWidth,double modelHalfHeight,int vertices,String alignment) {
    public static final int MAX_VERTICES=4096;
    // The reviewed rim.png's brightest band is at about .82 of its extent.
    // Place that band just outside the native portal's visible silhouette.
    public static final double HALO_SCALE=1.22;
    private static boolean valid(Point p){
        return p!=null&&Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z())
                &&Math.abs(p.x())<=128&&Math.abs(p.y())<=128&&Math.abs(p.z())<=128;
    }

    /** Input points are in the current world pass's camera-relative coordinates. */
    public static Optional<NativePortalFit> fit(List<Point> points,Point forward,Point cameraUp){
        if(points==null||points.size()<4||points.size()>MAX_VERTICES||points.size()%4!=0
                ||!valid(forward)||!valid(cameraUp)||points.stream().anyMatch(p->!valid(p)))return Optional.empty();
        var view=forward.unit();
        var up=cameraUp.unit();
        if(view.lengthSquared()<.9||up.lengthSquared()<.9)return Optional.empty();
        // Each four points is one actual baked quad in renderer order.
        // Largest nondegenerate face provides the portal plane when the
        // observed native model is planar. For crossed/volumetric meshes,
        // conservatively enclose its camera-facing rendered bounds instead.
        Point normal=Point.ZERO;double maxArea=0;
        for(int i=0;i<points.size();i+=4){
            Point a=points.get(i),b=points.get(i+1),c=points.get(i+2);
            Point n=b.sub(a).cross(c.sub(a));
            if(n.lengthSquared()>maxArea){maxArea=n.lengthSquared();normal=n.unit();}
        }
        if(maxArea<=.000001)return Optional.empty();
        Point centerHint=points.getFirst();
        if(normal.dot(centerHint)>0)normal=normal.scale(-1);
        Point modelUp=new Point(0,1,0).sub(normal.scale(normal.y())).unit();
        Point modelRight=modelUp.cross(normal).unit();
        double[] nativeExtent=extent(points,modelRight,modelUp,normal);
        boolean planar=modelUp.lengthSquared()>.9&&modelRight.lengthSquared()>.9
                &&nativeExtent[5]-nativeExtent[4]<=.30
                &&Math.abs(normal.dot(view))>=.2;
        Point right=planar?modelRight:view.cross(up).unit();
        Point fittedUp=planar?modelUp:up.sub(right.scale(up.dot(right))).unit();
        Point facing=planar?normal:right.cross(fittedUp).unit();
        if(facing.dot(view)>0)facing=facing.scale(-1);
        if(right.lengthSquared()<.9||fittedUp.lengthSquared()<.9||facing.lengthSquared()<.9)return Optional.empty();
        double[] e=extent(points,right,fittedUp,facing);
        double w=(e[1]-e[0])*.5,h=(e[3]-e[2])*.5;
        // Do not silently squash a large model into a small hitbox-shaped halo.
        // All decorative quads remain within the existing mesh safety bounds.
        if(w<.3||h<.4||w*HALO_SCALE>7.9||h*HALO_SCALE>7.9)return Optional.empty();
        double depth=planar?e[5]+.025:(e[4]+e[5])*.5+.025;
        Point center=right.scale((e[0]+e[1])*.5).add(fittedUp.scale((e[2]+e[3])*.5))
                .add(facing.scale(depth));
        if(!valid(center))return Optional.empty();
        return Optional.of(new NativePortalFit(center,right,fittedUp,w*HALO_SCALE,h*HALO_SCALE,
                w,h,points.size(),planar?"native-plane":"rendered-bounds"));
    }
    private static double[] extent(List<Point> points,Point right,Point up,Point normal){
        double[] e={Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,
                    Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,
                    Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(Point point:points){
            double x=point.dot(right),y=point.dot(up),z=point.dot(normal);
            e[0]=Math.min(e[0],x);e[1]=Math.max(e[1],x);
            e[2]=Math.min(e[2],y);e[3]=Math.max(e[3],y);
            e[4]=Math.min(e[4],z);e[5]=Math.max(e[5],z);
        }
        return e;
    }
}
