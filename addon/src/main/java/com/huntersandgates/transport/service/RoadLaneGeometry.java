package com.huntersandgates.transport.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.roads.NativeStreetCorridor;

/** Shared horizontal steering geometry. Height observations never commission a road. */
public final class RoadLaneGeometry {
    public record Point(int x, int z) {}
    public record Horizontal(double x, double z, double distance, int segment) {}
    public record SurfaceSample(double x, double y, double z, double distance, int segment) {}
    private final List<Point> points;
    private final long[] distances;
    private final boolean[] laneJoins;

    public RoadLaneGeometry(List<Point> points) {
        this.points=List.copyOf(points);
        if(points.size()<2)throw new IllegalArgumentException("Road needs two distinct points");
        distances=new long[points.size()];
        for(int i=1;i<points.size();i++){
            Point a=points.get(i-1),b=points.get(i);
            long dx=(long)b.x()-a.x(),dz=(long)b.z()-a.z();
            if(dx!=0&&dz!=0||dx==0&&dz==0)throw new IllegalArgumentException("Invalid road segment");
            distances[i]=Math.addExact(distances[i-1],Math.abs(dx)+Math.abs(dz));
        }
        laneJoins=laneJoins();
    }
    public long distance(){return distances[distances.length-1];}
    /** Raw block coordinates; caller selects its own height authority and adds block-center offsets. */
    public Horizontal sample(double along,double laneOffset){
        along=Math.clamp(along,0,distance());int segment=1;
        while(segment<distances.length-1&&distances[segment]<along)segment++;
        Point a=points.get(segment-1),b=points.get(segment);
        double t=(along-distances[segment-1])/Math.max(1,distances[segment]-distances[segment-1]);
        double x=a.x()+(b.x()-a.x())*t,z=a.z()+(b.z()-a.z())*t;
        double dx=Math.signum(b.x()-a.x()),dz=Math.signum(b.z()-a.z());
        double fromStart=along-distances[segment-1],toEnd=distances[segment]-along;
        boolean joinedStart=laneJoins[segment-1],joinedEnd=laneJoins[segment];
        double offset=laneOffset*Math.min(joinedStart?1:Math.clamp(fromStart/8,0,1),joinedEnd?1:Math.clamp(toEnd/8,0,1));
        x-=dz*offset;z+=dx*offset;
        double startWeight=joinedStart?Math.clamp(1-fromStart/8,0,1):0;
        double endWeight=joinedEnd?Math.clamp(1-toEnd/8,0,1):0;
        double weightTotal=Math.max(1,startWeight+endWeight);
        if(startWeight>0){
            Point previous=points.get(segment-2);double weight=startWeight/weightTotal;
            x-=Math.signum(a.z()-previous.z())*offset*weight;z+=Math.signum(a.x()-previous.x())*offset*weight;
        }
        if(endWeight>0){
            Point next=points.get(segment+1);double weight=endWeight/weightTotal;
            x-=Math.signum(next.z()-b.z())*offset*weight;z+=Math.signum(next.x()-b.x())*offset*weight;
        }
        return new Horizontal(x,z,along,segment);
    }
    private boolean[] laneJoins(){
        boolean[] joined=new boolean[points.size()];
        for(int at=1;at<points.size()-1;at++)
            joined[at]=(points.get(at-1).x()==points.get(at).x())!=(points.get(at).x()==points.get(at+1).x());
        for(int edge=0;edge<points.size()-1;edge++){
            if(distances[edge+1]-distances[edge]>=8)continue;
            boolean sameOuterDirection=edge>0&&edge+2<points.size()
                    &&Math.signum(points.get(edge).x()-points.get(edge-1).x())==Math.signum(points.get(edge+2).x()-points.get(edge+1).x())
                    &&Math.signum(points.get(edge).z()-points.get(edge-1).z())==Math.signum(points.get(edge+2).z()-points.get(edge+1).z());
            if(!sameOuterDirection)joined[edge]=joined[edge+1]=false;
        }
        for(int at=1;at<points.size();at++)if(distances[at]-distances[at-1]<8&&!joined[at-1])joined[at]=false;
        for(int at=points.size()-2;at>=0;at--)if(distances[at+1]-distances[at]<8&&!joined[at+1])joined[at]=false;
        return joined;
    }
    /** One transient observed footprint. No saved proof, tickets, live revalidation or vehicle clearance. */
    public static final class ObservedPath {
        private final RoadLaneGeometry geometry;
        private final NativeStreetCorridor.Result evidence;
        private final int halfWidth;
        private ObservedPath(RoadLaneGeometry geometry,NativeStreetCorridor.Result evidence,int halfWidth){
            this.geometry=geometry;this.evidence=evidence;this.halfWidth=halfWidth;
        }
        public long distance(){return geometry.distance();}
        public Optional<SurfaceSample> sample(double along,double laneOffset){
            if(!Double.isFinite(along)||!Double.isFinite(laneOffset)||along<0||along>distance()||Math.abs(laneOffset)>halfWidth)return Optional.empty();
            var at=geometry.sample(along,laneOffset);
            var column=new NativeStreetStrip.Point((int)Math.round(at.x()),(int)Math.round(at.z()));
            Integer height=evidence.footprint().get(column);
            if(height==null||height< -1024||height>5120)return Optional.empty();
            return Optional.of(new SurfaceSample(at.x()+.5,height/16.0,at.z()+.5,at.distance(),at.segment()));
        }
    }
    public static Optional<ObservedPath> observed(NativeStreetCorridor.Result evidence,int halfWidth){
        Objects.requireNonNull(evidence);
        if(!evidence.clear()||halfWidth<1||halfWidth>NativeStreetStrip.MAX_HALF_WIDTH
                ||evidence.distance()<1||evidence.distance()>NativeStreetCorridor.MAX_DISTANCE
                ||evidence.centerline().size()!=evidence.distance()+1||evidence.inspected()!=evidence.footprint().size()
                ||evidence.inspected()>NativeStreetCorridor.MAX_COLUMNS)return Optional.empty();
        var corners=new ArrayList<Point>();Point previous=null;int lastX=0,lastZ=0;
        for(var sample:evidence.centerline()){
            var at=sample.point();var height=evidence.footprint().get(at);
            if(height==null||height!=sample.surface16()||height< -1024||height>5120)return Optional.empty();
            var point=new Point(at.x(),at.z());
            if(previous==null)corners.add(point);
            else{
                long dx=(long)point.x()-previous.x(),dz=(long)point.z()-previous.z();
                if(Math.abs(dx)+Math.abs(dz)!=1)return Optional.empty();
                if((lastX!=0||lastZ!=0)&&(dx!=lastX||dz!=lastZ))corners.add(previous);
                lastX=(int)dx;lastZ=(int)dz;
            }
            previous=point;
        }
        corners.add(previous);
        if(corners.size()>NativeStreetCorridor.MAX_SEGMENTS+1)return Optional.empty();
        var geometry=new RoadLaneGeometry(corners);
        return geometry.distance()==evidence.distance()?Optional.of(new ObservedPath(geometry,evidence,halfWidth)):Optional.empty();
    }
}
