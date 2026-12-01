package com.huntersandgates.appearance;

import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Fit a bounded decorative rim to the already-rendered model, never its collision box. */
public record NativePortalFit(Vec3 center,Vec3 right,Vec3 up,double halfWidth,double halfHeight,
                              double modelHalfWidth,double modelHalfHeight,int vertices,String alignment) {
    public static final int MAX_VERTICES=4096;
    // The reviewed rim.png's brightest band is at about .82 of its extent.
    // Place that band just outside the native portal's visible silhouette.
    public static final double HALO_SCALE=1.22;
    private static boolean valid(Vec3 p){
        return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)
                &&Math.abs(p.x)<=128&&Math.abs(p.y)<=128&&Math.abs(p.z)<=128;
    }

    /** Input points are in the current world pass's camera-relative coordinates. */
    public static Optional<NativePortalFit> fit(List<Vec3> points,Vec3 forward,Vec3 cameraUp){
        if(points==null||points.size()<4||points.size()>MAX_VERTICES||points.size()%4!=0
                ||!valid(forward)||!valid(cameraUp)||points.stream().anyMatch(p->!valid(p)))return Optional.empty();
        var view=forward.normalize();
        var up=cameraUp.normalize();
        if(view.lengthSqr()<.9||up.lengthSqr()<.9)return Optional.empty();
        // Each four points is one actual baked quad in renderer order.
        // Largest nondegenerate face provides the portal plane when the
        // observed native model is planar. For crossed/volumetric meshes,
        // conservatively enclose its camera-facing rendered bounds instead.
        Vec3 normal=Vec3.ZERO;double maxArea=0;
        for(int i=0;i<points.size();i+=4){
            Vec3 a=points.get(i),b=points.get(i+1),c=points.get(i+2);
            Vec3 n=b.subtract(a).cross(c.subtract(a));
            if(n.lengthSqr()>maxArea){maxArea=n.lengthSqr();normal=n.normalize();}
        }
        if(maxArea<=.000001)return Optional.empty();
        Vec3 centerHint=points.getFirst();
        if(normal.dot(centerHint)>0)normal=normal.scale(-1);
        Vec3 modelUp=new Vec3(0,1,0).subtract(normal.scale(normal.y)).normalize();
        Vec3 modelRight=modelUp.cross(normal).normalize();
        double[] nativeExtent=extent(points,modelRight,modelUp,normal);
        boolean planar=modelUp.lengthSqr()>.9&&modelRight.lengthSqr()>.9
                &&nativeExtent[5]-nativeExtent[4]<=.30
                &&Math.abs(normal.dot(view))>=.2;
        Vec3 right=planar?modelRight:view.cross(up).normalize();
        Vec3 fittedUp=planar?modelUp:up.subtract(right.scale(up.dot(right))).normalize();
        Vec3 facing=planar?normal:right.cross(fittedUp).normalize();
        if(facing.dot(view)>0)facing=facing.scale(-1);
        if(right.lengthSqr()<.9||fittedUp.lengthSqr()<.9||facing.lengthSqr()<.9)return Optional.empty();
        double[] e=extent(points,right,fittedUp,facing);
        double w=(e[1]-e[0])*.5,h=(e[3]-e[2])*.5;
        // Do not silently squash a large model into a small hitbox-shaped halo.
        // All decorative quads remain within the existing mesh safety bounds.
        if(w<.3||h<.4||w*HALO_SCALE>7.9||h*HALO_SCALE>7.9)return Optional.empty();
        double depth=planar?e[5]+.025:(e[4]+e[5])*.5+.025;
        Vec3 center=right.scale((e[0]+e[1])*.5).add(fittedUp.scale((e[2]+e[3])*.5))
                .add(facing.scale(depth));
        if(!valid(center))return Optional.empty();
        return Optional.of(new NativePortalFit(center,right,fittedUp,w*HALO_SCALE,h*HALO_SCALE,
                w,h,points.size(),planar?"native-plane":"rendered-bounds"));
    }
    private static double[] extent(List<Vec3> points,Vec3 right,Vec3 up,Vec3 normal){
        double[] e={Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,
                    Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,
                    Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(Vec3 point:points){
            double x=point.dot(right),y=point.dot(up),z=point.dot(normal);
            e[0]=Math.min(e[0],x);e[1]=Math.max(e[1],x);
            e[2]=Math.min(e[2],y);e[3]=Math.max(e[3],y);
            e[4]=Math.min(e[4],z);e[5]=Math.max(e[5],z);
        }
        return e;
    }
}
