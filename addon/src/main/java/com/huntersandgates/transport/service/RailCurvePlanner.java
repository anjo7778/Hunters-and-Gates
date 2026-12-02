package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import java.util.*;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;
import org.mtr.core.tool.Angle;

/** Bounded native curve fitting around the road's small alignment jogs. Every accepted curve has a real reserved swept volume. */
final class RailCurvePlanner {
    private static final int INTERVAL=16, MAX_ANCHORS=16384, MAX_CANDIDATES=262144;
    private record Anchor(long distance,Position position,Angle heading) {}
    private RailCurvePlanner(){}
    static List<Rail> fit(RoadVehicleRoute.Path path,InfrastructurePlan facilities,RailInfrastructurePlan.Stop from,RailInfrastructurePlan.Stop to){
        TreeSet<Long> offsets=new TreeSet<>();offsets.add(0L);offsets.add(path.distance());
        for(long p=INTERVAL;p<path.distance();p+=INTERVAL)offsets.add(p);
        long accumulated=0;
        for(int i=1;i<path.points().size();i++){
            var a=path.points().get(i-1);var b=path.points().get(i);accumulated+=Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());
            for(int offset:new int[]{-32,-24,-16,16,24,32})if(accumulated+offset>0&&accumulated+offset<path.distance())offsets.add(accumulated+offset);
        }
        if(offsets.size()>MAX_ANCHORS)throw new IllegalArgumentException("native_curve_anchor_budget");
        List<Anchor> anchors=new ArrayList<>();
        for(long offset:offsets){
            var point=path.sample(offset,0);var next=path.sample(Math.min(path.distance(),offset+1),0);
            Position position=new Position(Math.round(point.x()-.5),(long)Math.ceil(point.y())+RailInfrastructurePlan.HEIGHT-1,Math.round(point.z()-.5));
            Angle heading=offset==0?MtrNativeAdapter.heading(from.inside(),from.entrance()):offset==path.distance()?MtrNativeAdapter.heading(to.entrance(),to.inside()):
                    Angle.fromAngle((float)Math.toDegrees(Math.atan2(next.z()-point.z(),next.x()-point.x())));
            anchors.add(new Anchor(offset,position,heading));
        }
        double[] cost=new double[anchors.size()];Arrays.fill(cost,Double.POSITIVE_INFINITY);cost[0]=0;
        int[] previous=new int[anchors.size()];Arrays.fill(previous,-1);Rail[] selected=new Rail[anchors.size()];int examined=0;
        for(int i=0;i<anchors.size()-1;i++){
            if(!Double.isFinite(cost[i]))continue;var a=anchors.get(i);
            for(int j=i+1;j<anchors.size()&&anchors.get(j).distance-a.distance<=256;j++){
                if(++examined>MAX_CANDIDATES)throw new IllegalArgumentException("native_curve_candidate_budget");var b=anchors.get(j);
                Rail rail;
                try{rail=MtrNativeAdapter.rail(a.position,a.heading,b.position,b.heading.getOpposite(),TransportMode.TRAIN,false,false,false);}catch(IllegalArgumentException invalid){continue;}
                double length=rail.railMath.getLength();var radii=rail.railMath.getHorizontalRadii();
                if(length>256||length>(b.distance-a.distance)*1.6+16||radii.leftDouble()>0&&radii.leftDouble()<RailInfrastructurePlan.RADIUS-.01||radii.rightDouble()>0&&radii.rightDouble()<RailInfrastructurePlan.RADIUS-.01)continue;
                double candidate=cost[i]+length+16;
                if(candidate>=cost[j]||!clear(rail,facilities,from.id(),to.id()))continue;
                cost[j]=candidate;previous[j]=i;selected[j]=rail;
            }
        }
        if(previous[anchors.size()-1]<0)throw new IllegalArgumentException("no_collision_free_native_curve_with_16m_radius");
        List<Rail> result=new ArrayList<>();for(int i=anchors.size()-1;i>0;i=previous[i])result.add(selected[i]);Collections.reverse(result);return List.copyOf(result);
    }
    private static boolean clear(Rail rail,InfrastructurePlan facilities,String from,String to){
        Set<InfrastructurePlan.Facility> nearby=new HashSet<>();var math=rail.railMath;
        for(int z=Math.floorDiv((int)math.minZ-10,16);z<=Math.floorDiv((int)math.maxZ+10,16);z++)
            for(int x=Math.floorDiv((int)math.minX-10,16);x<=Math.floorDiv((int)math.maxX+10,16);x++)
                for(var facility:facilities.atChunk(x,z))if(!facility.id().equals(from)&&!facility.id().equals(to))nearby.add(facility);
        if(nearby.isEmpty())return true;
        for(double along=0;along<=math.getLength()+1;along+=2){var p=math.getPosition(Math.min(along,math.getLength()),false);
            for(var facility:nearby){var f=facility.footprint();
                if(p.x()>=f.minX()-10&&p.x()<=f.maxX()+11&&p.z()>=f.minZ()-10&&p.z()<=f.maxZ()+11)return false;
            }
        }
        return true;
    }
}
