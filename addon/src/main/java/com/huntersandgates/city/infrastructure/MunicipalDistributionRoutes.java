package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import java.util.*;

/** Frozen road corridors for a subsequent physical utility writer. These
 * routes neither construct a conduit nor certify that an endpoint is supplied.
 * No world access, new terrain survey, foreign-city shortcut or owner mutation. */
public final class MunicipalDistributionRoutes {
    public static final int MAX_CITY_VISITS=8192,MAX_ROUTE_BLOCKS=32768,MAX_ROUTE_VERTICES=2048;
    public enum Hold { SOURCE_ACCESS_MISSING, FACILITY_ACCESS_MISSING, LOCAL_ROAD_DISCONNECTED, ROUTE_LIMIT }
    public record Route(String source,String destination,SiteKey site,List<RoadConstructionPlan.Vertex> vertices,long blocks){
        public Route{
            Objects.requireNonNull(source);Objects.requireNonNull(destination);Objects.requireNonNull(site);
            vertices=List.copyOf(vertices);
            if(source.equals(destination)||vertices.isEmpty()||vertices.size()>MAX_ROUTE_VERTICES||blocks<0||blocks>MAX_ROUTE_BLOCKS)
                throw new IllegalArgumentException("Invalid bounded distribution route");
            long distance=0;
            for(int i=1;i<vertices.size();i++){
                var a=vertices.get(i-1).point();var b=vertices.get(i).point();
                if(a.equals(b)||a.x()!=b.x()&&a.z()!=b.z())throw new IllegalArgumentException("Non-orthogonal distribution route");
                distance=Math.addExact(distance,distance(a,b));
            }
            if(distance!=blocks)throw new IllegalArgumentException("Distribution distance does not match its original vertices");
        }
    }
    public record Plan(String infrastructure,String roads,List<Route> routes,Map<String,Hold> held){
        public Plan{routes=List.copyOf(routes);held=Collections.unmodifiableMap(new TreeMap<>(held));}
    }
    private record Edge(int to,long blocks){}
    private record Visit(int vertex,long blocks){}
    private MunicipalDistributionRoutes(){}

    public static Plan create(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){return create(infrastructure,roads,graph,cities,-1);}
    public static Plan forCountry(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities,int country){
        if(country<0||country>31)throw new IllegalArgumentException("Invalid original conduit country");
        return create(infrastructure,roads,graph,cities,country);
    }
    private static Plan create(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities,int country){
        Objects.requireNonNull(infrastructure);Objects.requireNonNull(roads);Objects.requireNonNull(graph);Objects.requireNonNull(cities);
        if(!infrastructure.roadFingerprint().equals(roads.snapshot().graph())||!graph.fingerprint().equals(roads.snapshot().graph())
                ||!infrastructure.geometryFingerprint().equals(cities.fingerprint())
                ||!roads.snapshot().geometry().equals(cities.fingerprint()))
            throw new IllegalArgumentException("Distribution requires the exact original infrastructure, roads and city bounds");
        var vertices=roads.vertices();var indices=new HashMap<Point,Integer>();
        var adjacency=new ArrayList<List<Edge>>(vertices.size());
        for(int i=0;i<vertices.size();i++){indices.put(vertices.get(i).point(),i);adjacency.add(new ArrayList<>());}
        for(var span:roads.spans()){
            var a=vertices.get(span.from()).point();var b=vertices.get(span.to()).point();long distance=distance(a,b);
            adjacency.get(span.from()).add(new Edge(span.to(),distance));adjacency.get(span.to()).add(new Edge(span.from(),distance));
        }
        for(var edges:adjacency)edges.sort(Comparator.comparingInt(Edge::to));
        var access=new HashMap<String,RoadConstructionPlan.AccessSpur>();
        for(var spur:roads.snapshot().access())if(access.putIfAbsent(spur.id(),spur)!=null)
            throw new IllegalArgumentException("Duplicate original facility access");
        var groups=new TreeMap<SiteKey,List<InfrastructurePlan.Facility>>();
        var graphNodes=new HashMap<String,RoadNetworkPlan.Node>();for(var node:graph.nodes())graphNodes.put(node.id(),node);
        for(var f:infrastructure.facilities())if(f.municipalServices()&&(country<0||f.countryId()==country))groups.computeIfAbsent(f.site(),ignored->new ArrayList<>()).add(f);
        var routes=new ArrayList<Route>();var held=new TreeMap<String,Hold>();
        for(var entry:groups.entrySet()){
            var group=entry.getValue();group.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var source=group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var corridors=new Corridors();
            for(var edge:graph.edges())if(edge.kind()==RoadNetworkPlan.EdgeKind.LOCAL){
                var from=Objects.requireNonNull(graphNodes.get(edge.from()));var to=Objects.requireNonNull(graphNodes.get(edge.to()));
                if(from.countryId()==entry.getKey().countryId()&&from.cityId()==entry.getKey().cityId()
                        &&to.countryId()==entry.getKey().countryId()&&to.cityId()==entry.getKey().cityId())corridors.add(edge.waypoints());
            }
            for(var street:roads.snapshot().streets())if(street.city().equals(entry.getKey()))corridors.add(List.of(street.first(),street.second()));
            for(var spur:access.values())if(spur.city().equals(entry.getKey()))corridors.add(spur.waypoints());
            corridors.sort();
            Integer origin=endpoint(source,access,indices);
            if(origin==null){
                for(var target:group)if(!target.equals(source))held.put(target.id(),Hold.SOURCE_ACCESS_MISSING);
                continue;
            }
            var targets=new TreeMap<String,Integer>();
            for(var target:group)if(!target.equals(source)){
                Integer index=endpoint(target,access,indices);
                if(index==null)held.put(target.id(),Hold.FACILITY_ACCESS_MISSING);
                else targets.put(target.id(),index);
            }
            if(targets.isEmpty())continue;
            var needed=new HashSet<>(targets.values());var settled=new HashSet<Integer>();
            var distance=new HashMap<Integer,Long>();var parent=new HashMap<Integer,Integer>();
            var queue=new PriorityQueue<Visit>(Comparator.comparingLong(Visit::blocks).thenComparingInt(Visit::vertex));
            distance.put(origin,0L);queue.add(new Visit(origin,0));boolean limited=false;
            while(!queue.isEmpty()&&!needed.isEmpty()){
                var current=queue.remove();
                if(current.blocks()!=distance.getOrDefault(current.vertex(),Long.MAX_VALUE)||settled.contains(current.vertex()))continue;
                if(settled.size()>=MAX_CITY_VISITS){limited=true;break;}
                settled.add(current.vertex());needed.remove(current.vertex());
                for(var edge:adjacency.get(current.vertex())){
                    if(settled.contains(edge.to())||!corridors.covers(vertices.get(current.vertex()).point(),vertices.get(edge.to()).point()))continue;
                    long next=Math.addExact(current.blocks(),edge.blocks());
                    if(next>MAX_ROUTE_BLOCKS)continue;
                    if(next<distance.getOrDefault(edge.to(),Long.MAX_VALUE)){
                        distance.put(edge.to(),next);parent.put(edge.to(),current.vertex());queue.add(new Visit(edge.to(),next));
                    }
                }
            }
            for(var target:targets.entrySet()){
                if(!settled.contains(target.getValue())){
                    held.put(target.getKey(),limited?Hold.ROUTE_LIMIT:Hold.LOCAL_ROAD_DISCONNECTED);continue;
                }
                var path=new ArrayList<RoadConstructionPlan.Vertex>();int cursor=target.getValue();
                while(true){
                    path.add(vertices.get(cursor));
                    if(cursor==origin||path.size()>MAX_ROUTE_VERTICES)break;
                    var previous=parent.get(cursor);if(previous==null)throw new IllegalStateException("Missing original road parent");
                    cursor=previous;
                }
                if(path.size()>MAX_ROUTE_VERTICES){held.put(target.getKey(),Hold.ROUTE_LIMIT);continue;}
                Collections.reverse(path);
                routes.add(new Route(source.id(),target.getKey(),entry.getKey(),path,distance.get(target.getValue())));
            }
        }
        return new Plan(infrastructure.fingerprint(),roads.fingerprint(),routes,held);
    }
    private static Integer endpoint(InfrastructurePlan.Facility facility,Map<String,RoadConstructionPlan.AccessSpur> access,Map<Point,Integer> indices){
        var spur=access.get(facility.id());var entrance=new Point(facility.entrance().getX(),facility.entrance().getZ());
        return spur!=null&&spur.city().equals(facility.site())&&spur.entrance().equals(entrance)&&spur.groundY()==facility.groundY()?indices.get(entrance):null;
    }
    private record Line(boolean horizontal,int constant){}
    private record Interval(int min,int max){}
    /** Admission follows original same-city corridor identities, including
     * legitimate annex driveways outside the scenic provider's chunk box. */
    private static final class Corridors{
        private final Map<Line,List<Interval>> lines=new HashMap<>();
        void add(List<Point> path){
            for(int i=1;i<path.size();i++){
                var a=path.get(i-1);var b=path.get(i);boolean horizontal=a.z()==b.z();
                if(!horizontal&&a.x()!=b.x())throw new IllegalArgumentException("Non-orthogonal original corridor");
                int start=horizontal?a.x():a.z(),end=horizontal?b.x():b.z();
                lines.computeIfAbsent(new Line(horizontal,horizontal?a.z():a.x()),ignored->new ArrayList<>()).add(new Interval(Math.min(start,end),Math.max(start,end)));
            }
        }
        void sort(){for(var values:lines.values())values.sort(Comparator.comparingInt(Interval::min).thenComparingInt(Interval::max));}
        boolean covers(Point a,Point b){
            boolean horizontal=a.z()==b.z();if(!horizontal&&a.x()!=b.x())return false;
            var values=lines.get(new Line(horizontal,horizontal?a.z():a.x()));if(values==null)return false;
            int start=horizontal?a.x():a.z(),end=horizontal?b.x():b.z(),at=Math.min(start,end),maximum=Math.max(start,end);
            for(var value:values){if(value.max()<at)continue;if(value.min()>at)return false;at=value.max();if(at>=maximum)return true;}
            return false;
        }
    }
    private static long distance(Point a,Point b){return Math.addExact(Math.abs((long)a.x()-b.x()),Math.abs((long)a.z()-b.z()));}
}
