package com.huntersandgates.families.sans.ranged;

import java.util.Arrays;
import java.util.OptionalDouble;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Geometry only. Loaded-world collision, native hostility/LOS, committed
 * aim/output, funding, per-target exposure and tick work limits remain required.
 * Inflating an AABB alone over-hits its corners; use the actual segment distance
 * for the round beam envelope. No world query, movement or damage occurs here. */
public final class RangedBeamGeometry {
    /** Single-trace scratch only. Reuse avoids array allocation for every
     * block/shape in a bounded native batch; never share across nested traces. */
    static final class Workspace {
        final double[] p=new double[3],d=new double[3],low=new double[3],high=new double[3],split=new double[8];
        void set(Vec3 start,Vec3 end,AABB box){
            p[0]=start.x;p[1]=start.y;p[2]=start.z;
            d[0]=end.x-start.x;d[1]=end.y-start.y;d[2]=end.z-start.z;
            low[0]=box.minX;low[1]=box.minY;low[2]=box.minZ;
            high[0]=box.maxX;high[1]=box.maxY;high[2]=box.maxZ;
        }
    }
    private RangedBeamGeometry() {}
    private static boolean finite(Vec3 point){return point!=null&&Double.isFinite(point.lengthSqr());}
    private static boolean finite(AABB box){return box!=null&&Double.isFinite(box.minX)&&Double.isFinite(box.minY)
            &&Double.isFinite(box.minZ)&&Double.isFinite(box.maxX)&&Double.isFinite(box.maxY)&&Double.isFinite(box.maxZ)
            &&box.minX<=box.maxX&&box.minY<=box.maxY&&box.minZ<=box.maxZ;}
    public static boolean intersects(Vec3 start,Vec3 end,double width,AABB target){
        if(!Double.isFinite(width)||width<=0||width>4)throw new IllegalArgumentException("Approved finite beam width required");
        return distanceSquared(start,end,target)<=width*width*.25;
    }
    /** Earliest contact of the finite round beam envelope with one actual
     * collision box. Solve each face interval's quadratic directly instead of
     * repeatedly allocating/reevaluating whole prefix traces. This remains
     * geometry only: the caller owns loaded native shape reads. */
    public static OptionalDouble firstContact(Vec3 start,Vec3 end,double width,AABB target){
        return firstContact(start,end,width,target,new Workspace());
    }
    static OptionalDouble firstContact(Vec3 start,Vec3 end,double width,AABB target,Workspace workspace){
        if(!Double.isFinite(width)||width<=0||width>4||!finite(start)||!finite(end)||!finite(target)
                ||!Double.isFinite(start.distanceToSqr(end)))throw new IllegalArgumentException("Finite beam and target bounds required");
        workspace.set(start,end,target);
        double[] p=workspace.p,d=workspace.d,low=workspace.low,high=workspace.high;
        double radiusSquared=width*width*.25;
        if(at(p,d,low,high,0)<=radiusSquared)return OptionalDouble.of(0);
        double[] split=workspace.split;int count=2;split[0]=0;split[1]=1;
        for(int axis=0;axis<3;axis++)if(d[axis]!=0){
            double first=(low[axis]-p[axis])/d[axis],second=(high[axis]-p[axis])/d[axis];
            if(first>0&&first<1)split[count++]=first;
            if(second>0&&second<1)split[count++]=second;
        }
        Arrays.sort(split,0,count);
        for(int i=0;i<count-1;i++){
            double from=split[i],to=split[i+1];if(from==to)continue;
            if(at(p,d,low,high,from)<=radiusSquared)return OptionalDouble.of(from);
            double middle=(from+to)*.5,a=0,b=0,c=-radiusSquared;
            for(int axis=0;axis<3;axis++){
                double point=p[axis]+d[axis]*middle;
                if(point<low[axis]||point>high[axis]){
                    double face=point<low[axis]?low[axis]:high[axis];
                    double offset=(p[axis]-face)+d[axis]*from;
                    a+=d[axis]*d[axis];b+=d[axis]*offset;c+=offset*offset;
                }
            }
            if(a==0||b>=0)continue;
            double closest=Math.max(0,Math.min(to-from,-b/a));
            if(at(p,d,low,high,from+closest)>radiusSquared)continue;
            // Since the interval's actual minimum touches, a tiny negative
            // discriminant can only be arithmetic rounding at tangency.
            double root=Math.sqrt(Math.max(0,Math.fma(-a,c,b*b)));
            double local=c/(-b+root);
            return OptionalDouble.of(Math.max(from,Math.min(to,from+local)));
        }
        return at(p,d,low,high,1)<=radiusSquared?OptionalDouble.of(1):OptionalDouble.empty();
    }
    /** Exact piecewise quadratic minimum, including points/parallel segments.
     * Each slab plane splits the segment at a change in its nearest box face;
     * within one interval the squared distance is one convex quadratic. */
    public static double distanceSquared(Vec3 start,Vec3 end,AABB box){
        return distanceSquared(start,end,box,new Workspace());
    }
    static double distanceSquared(Vec3 start,Vec3 end,AABB box,Workspace workspace){
        if(!finite(start)||!finite(end)||!finite(box)||!Double.isFinite(start.distanceToSqr(end)))
            throw new IllegalArgumentException("Finite beam and target bounds required");
        workspace.set(start,end,box);
        double[] p=workspace.p,d=workspace.d,low=workspace.low,high=workspace.high,split=workspace.split;
        int count=2;split[0]=0;split[1]=1;
        for(int axis=0;axis<3;axis++)if(d[axis]!=0){
            double first=(low[axis]-p[axis])/d[axis],second=(high[axis]-p[axis])/d[axis];
            if(first>0&&first<1)split[count++]=first;
            if(second>0&&second<1)split[count++]=second;
        }
        Arrays.sort(split,0,count);
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<count;i++)best=Math.min(best,at(p,d,low,high,split[i]));
        for(int i=0;i<count-1;i++){
            double from=split[i],to=split[i+1];if(from==to)continue;
            double mid=(from+to)*.5,a=0,b=0;
            for(int axis=0;axis<3;axis++){
                double point=p[axis]+d[axis]*mid;
                if(point<low[axis]||point>high[axis]){
                    double face=point<low[axis]?low[axis]:high[axis];
                    a+=d[axis]*d[axis];b+=d[axis]*(p[axis]-face);
                }
            }
            if(a>0)best=Math.min(best,at(p,d,low,high,Math.max(from,Math.min(to,-b/a))));
        }
        return best;
    }
    private static double at(double[] p,double[] d,double[] low,double[] high,double t){
        double result=0;
        for(int axis=0;axis<3;axis++){
            double value=p[axis]+d[axis]*t;
            double distance=Math.max(low[axis]-value,Math.max(0,value-high[axis]));
            result+=distance*distance;
        }
        return result;
    }
}
