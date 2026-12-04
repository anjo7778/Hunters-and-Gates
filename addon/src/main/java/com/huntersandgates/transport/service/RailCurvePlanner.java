package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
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
    static List<Rail> fit(RoadVehicleRoute.Path path,RoadConstructionPlan roads,InfrastructurePlan facilities,RailInfrastructurePlan.Stop from,RailInfrastructurePlan.Stop to){
        var clearance=new RoadClearance(roads);
        try { return fit(path,clearance,facilities,from,to,false); }
        catch(IllegalArgumentException centerlineRejected) {
            if(!centerlineRejected.getMessage().startsWith("no_collision_free_native_curve"))throw centerlineRejected;
            return fit(path,clearance,facilities,from,to,true);
        }
    }
    private static List<Rail> fit(RoadVehicleRoute.Path path,RoadClearance clearance,InfrastructurePlan facilities,RailInfrastructurePlan.Stop from,RailInfrastructurePlan.Stop to,boolean expandApproaches){
        TreeSet<Long> offsets=new TreeSet<>();offsets.add(0L);offsets.add(path.distance());
        for(long p=INTERVAL;p<path.distance();p+=INTERVAL)offsets.add(p);
        long accumulated=0;List<Long> corners=new ArrayList<>();
        for(int i=1;i<path.points().size();i++){
            var a=path.points().get(i-1);var b=path.points().get(i);accumulated+=Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());
            if(i<path.points().size()-1)corners.add(accumulated);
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
            // A road apron turns after 12m in compact cities. Native trains need
            // 16m. The rail reservation may use the clear four/eight metres next
            // to that apron; its native swept volume is checked before admission.
            if(expandApproaches && offset>0 && offset<path.distance()
                    && (offset<128 || offset>path.distance()-128 || corners.stream().anyMatch(c->Math.abs(c-offset)<=48))) {
                for(int lateral:new int[]{-4,4,-8,8})anchors.add(new Anchor(offset,
                        position.offset(Math.round(-heading.sin*lateral),0,Math.round(heading.cos*lateral)),heading));
            }
        }
        if(anchors.size()>MAX_ANCHORS)throw new IllegalArgumentException("native_curve_anchor_budget");
        double[] cost=new double[anchors.size()];Arrays.fill(cost,Double.POSITIVE_INFINITY);cost[0]=0;
        int[] previous=new int[anchors.size()];Arrays.fill(previous,-1);Rail[] selected=new Rail[anchors.size()];int examined=0;Map<String,Integer> blockers=new TreeMap<>();
        for(int i=0;i<anchors.size()-1;i++){
            if(!Double.isFinite(cost[i]))continue;var a=anchors.get(i);
            for(int j=i+1;j<anchors.size()&&anchors.get(j).distance-a.distance<=256;j++){
                if(anchors.get(j).distance==a.distance)continue;
                if(++examined>MAX_CANDIDATES)throw new IllegalArgumentException("native_curve_candidate_budget");var b=anchors.get(j);
                Rail rail;
                try{rail=MtrNativeAdapter.rail(a.position,a.heading,b.position,b.heading.getOpposite(),TransportMode.TRAIN,false,false,false);}catch(IllegalArgumentException invalid){continue;}
                double length=rail.railMath.getLength();var radii=rail.railMath.getHorizontalRadii();
                if(length>256||length>(b.distance-a.distance)*1.6+16||radii.leftDouble()>0&&radii.leftDouble()<RailInfrastructurePlan.RADIUS-.01||radii.rightDouble()>0&&radii.rightDouble()<RailInfrastructurePlan.RADIUS-.01)continue;
                double candidate=cost[i]+length+16;
                if(candidate>=cost[j]||!clear(rail,facilities,from.id(),to.id(),blockers)||!clearance.clear(rail,blockers))continue;
                cost[j]=candidate;previous[j]=i;selected[j]=rail;
            }
        }
        if(previous[anchors.size()-1]<0){
            int furthest=0;for(int i=1;i<anchors.size();i++)if(Double.isFinite(cost[i]))furthest=i;
            var at=anchors.get(furthest);String nearby=blockers.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(4).map(e->e.getKey()+"="+e.getValue()).collect(java.util.stream.Collectors.joining(","));
            throw new IllegalArgumentException("no_collision_free_native_curve_with_16m_radius:reached="+at.distance+"/"+path.distance()+"@"+at.position.getX()+","+at.position.getZ()+":blocked="+nearby);
        }
        List<Rail> result=new ArrayList<>();for(int i=anchors.size()-1;i>0;i=previous[i])result.add(selected[i]);Collections.reverse(result);return List.copyOf(result);
    }
    /** A long native vertical curve can cut through a road crest even when
     * both endpoints are safely elevated. Validate its actual discrete deck
     * and beam footprint before admitting it to the published rail plan. */
    private static final class RoadClearance {
        private static final int MAX_CACHED_COLUMNS=131072;
        private static final int MAX_CURVE_COLUMNS=16384;
        private static final class Nearest {double squared;int y;Nearest(double squared,int y){this.squared=squared;this.y=y;}}
        private final RoadConstructionPlan roads;
        private final Map<Long,Integer> floors=new HashMap<>();
        RoadClearance(RoadConstructionPlan roads){this.roads=roads;}
        boolean clear(Rail rail,Map<String,Integer> blockers){
            var math=rail.railMath;double length=math.getLength();
            int minimum=Integer.MAX_VALUE;
            for(double along=0;along<length;along++)minimum=Math.min(minimum,(int)Math.floor(math.getPosition(along,false).y()));
            minimum=Math.min(minimum,(int)Math.floor(math.getPosition(length,false).y()));
            var upper=roads.maximumFloor((int)math.minX-10,(int)math.minZ-10,(int)math.maxX+10,(int)math.maxZ+10);
            if(upper.isEmpty()||minimum-2>upper.getAsInt()+RoadConstructionPlan.CLEARANCE+2)return true;
            Map<Long,Nearest> columns=new HashMap<>();
            for(double along=0;along<=Math.ceil(length);along++){
                var p=math.getPosition(Math.min(along,length),false);int railY=(int)Math.floor(p.y());
                for(int z=(int)Math.floor(p.z()-9);z<=(int)Math.floor(p.z()+9);z++)
                    for(int x=(int)Math.floor(p.x()-9);x<=(int)Math.floor(p.x()+9);x++){
                        double squared=(p.x()-x-.5)*(p.x()-x-.5)+(p.z()-z-.5)*(p.z()-z-.5);
                        boolean beam=(Math.floorMod(x,16)<=1||Math.floorMod(z,16)<=1)&&squared>3.5*3.5&&squared<=8.5*8.5;
                        if(squared>3.5*3.5&&!beam)continue;
                        long key=((long)x<<32)|(z&0xffffffffL);var closest=columns.get(key);
                        if(closest==null){if(columns.size()>=MAX_CURVE_COLUMNS)throw new IllegalArgumentException("native_curve_clearance_budget");
                            columns.put(key,new Nearest(squared,railY));}
                        else if(squared<closest.squared){closest.squared=squared;closest.y=railY;}
                    }
            }
            // Construction uses the nearest native sample at each column.
            // Checking every sample within the beam radius would incorrectly
            // compare a lower point eight metres behind an uphill road crest.
            for(var entry:columns.entrySet()){
                long key=entry.getKey();Integer floor=floors.get(key);
                if(floor==null){if(floors.size()>=MAX_CACHED_COLUMNS)floors.clear();
                    floor=roads.surface((int)(key>>32),(int)key).map(RoadConstructionPlan.Column::floorY).orElse(Integer.MIN_VALUE);floors.put(key,floor);}
                if(floor!=Integer.MIN_VALUE&&entry.getValue().y-2<=floor+RoadConstructionPlan.CLEARANCE+2){
                    blockers.merge("road_clearance",1,Integer::sum);return false;
                }
            }
            return true;
        }
    }
    private static boolean clear(Rail rail,InfrastructurePlan facilities,String from,String to,Map<String,Integer> blockers){
        Set<InfrastructurePlan.Facility> nearby=new HashSet<>();var math=rail.railMath;
        for(int z=Math.floorDiv((int)math.minZ-10,16);z<=Math.floorDiv((int)math.maxZ+10,16);z++)
            for(int x=Math.floorDiv((int)math.minX-10,16);x<=Math.floorDiv((int)math.maxX+10,16);x++)
                for(var facility:facilities.atChunk(x,z))if(!facility.id().equals(from)&&!facility.id().equals(to))nearby.add(facility);
        if(nearby.isEmpty())return true;
        // Test the actual discrete construction footprint. A blanket twenty-block
        // strip incorrectly rejects the eighteen-block annex approaches even when
        // every native deck and pier column is clear.
        for(double along=0;along<=math.getLength()+.5;along+=.5){var p=math.getPosition(Math.min(along,math.getLength()),false);
            for(var facility:nearby){var f=facility.footprint();
                if(p.x()<f.minX()-10||p.x()>f.maxX()+11||p.z()<f.minZ()-10||p.z()>f.maxZ()+11)continue;
                int y=(int)Math.floor(p.y());
                int minX=Math.max(f.minX(),(int)Math.floor(p.x()-9)),maxX=Math.min(f.maxX(),(int)Math.floor(p.x()+9));
                int minZ=Math.max(f.minZ(),(int)Math.floor(p.z()-9)),maxZ=Math.min(f.maxZ(),(int)Math.floor(p.z()+9));
                for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
                    double d=Math.hypot(p.x()-x-.5,p.z()-z-.5);boolean cross=Math.floorMod(x,16)<=1||Math.floorMod(z,16)<=1;
                    boolean deck=d<=4&&y+7>=facility.minimumY()&&y-2<=facility.maximumY();
                    boolean beam=cross&&d>3.5&&d<=8.5&&y-2>=facility.minimumY()&&y-2<=facility.maximumY();
                    boolean pier=cross&&d>=7.5&&d<=8.5&&y-2>=facility.minimumY();
                    if(deck||beam||pier){blockers.merge(facility.id(),1,Integer::sum);return false;}
                }
            }
        }
        return true;
    }
}
