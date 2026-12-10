package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;
import org.mtr.core.tool.Angle;
import org.mtr.core.tool.Vector;

/** Frozen native curves and matching construction reservation, established before any city feature runs. */
public final class RailInfrastructurePlan {
    public static final String POLICY = "elevated_native_rail_v6_two_sided_platforms";
    public static final int HEIGHT = 13, RADIUS = 16, SUPPORT_DEPTH = 272, MAX_RAILS = 131072, MAX_LINKS = 1024;
    public record Stop(String id, InfrastructurePlan.Facility facility, Position inside, Position entrance, Rail track, boolean depot) {
        public BlockPos boarding() {
            if(track.getTransportMode()==TransportMode.BOAT)return WaterwayPlan.dock(facility).boarding();
            if(track.getTransportMode()==TransportMode.AIRPLANE)return new BlockPos((int)entrance.getX()-2*Long.signum(entrance.getX()-inside.getX()),(int)inside.getY()+3,(int)inside.getZ()-3);
            long x = (inside.getX() + entrance.getX()) / 2, z = (inside.getZ() + entrance.getZ()) / 2;
            return new BlockPos((int)x + (inside.getZ() != entrance.getZ() ? 3 : 0), (int)inside.getY() + 1,
                    (int)z + (inside.getX() != entrance.getX() ? 3 : 0));
        }
    }
    public record Link(String id, String from, String to, long distance, List<String> rails) {}
    public record Column(int y, int distance, boolean support, boolean beam) {}
    public record Track(Rail rail, List<Vector> samples) {}
    private final String fingerprint;
    private final List<Stop> stops;
    private final List<Link> links;
    private final List<String> omissions;
    private final Map<String,Track> tracks;
    private final Map<Long,List<Track>> chunks;
    private final Map<Long,List<Track>> localSamples;
    private final Map<String,Stop> byId;
    private final WaterwayPlan waterways;
    private final AirApproachPlan airspace;
    private final RoadConstructionPlan roads;
    private RailInfrastructurePlan(String fingerprint, List<Stop> stops, List<Link> links, List<String> omissions, Map<String,Track> tracks) {
        this(fingerprint,stops,links,omissions,tracks,null,AirApproachPlan.empty());
    }
    private RailInfrastructurePlan(String fingerprint, List<Stop> stops, List<Link> links, List<String> omissions, Map<String,Track> tracks,WaterwayPlan waterways,AirApproachPlan airspace) {
        this(fingerprint,stops,links,omissions,tracks,waterways,airspace,null);
    }
    private RailInfrastructurePlan(String fingerprint, List<Stop> stops, List<Link> links, List<String> omissions, Map<String,Track> tracks,WaterwayPlan waterways,AirApproachPlan airspace,RoadConstructionPlan roads) {
        this.fingerprint=fingerprint; this.stops=List.copyOf(stops); this.links=List.copyOf(links); this.omissions=List.copyOf(omissions); this.tracks=Map.copyOf(tracks);this.waterways=waterways;this.airspace=airspace;
        this.roads=roads;
        Map<String,Stop> stopMap=new HashMap<>(); stops.forEach(s->stopMap.put(s.id(),s)); byId=Map.copyOf(stopMap);
        Map<Long,List<Track>> index=new HashMap<>(),local=new HashMap<>();
        for(Track track:tracks.values()){
            int radius=track.rail.getTransportMode()==TransportMode.AIRPLANE?19:10;
            RailChunkSamples.index(track.samples,radius,Vector::x,Vector::z).forEach((key,samples)->{
                index.computeIfAbsent(key,ignored->new ArrayList<>()).add(track);
                local.computeIfAbsent(key,ignored->new ArrayList<>()).add(new Track(track.rail,samples));
            });
        }
        index.replaceAll((key,value)->List.copyOf(value));local.replaceAll((key,value)->List.copyOf(value));
        chunks=Collections.unmodifiableMap(index);localSamples=Collections.unmodifiableMap(local);
    }
    public String fingerprint(){return fingerprint;} public List<Stop> stops(){return stops;} public List<Link> links(){return links;}
    public List<String> omissions(){return omissions;} public Collection<Track> tracks(){return tracks.values();}
    public List<String> waterwayExclusions(){return waterways==null?List.of():waterways.exclusions();}
    public Optional<Stop> stop(String id){return Optional.ofNullable(byId.get(id));}
    public List<Track> atChunk(int x,int z){return chunks.getOrDefault(ChunkPos.asLong(x,z),List.of());}
    private List<Track> localAtChunk(int x,int z){return localSamples.getOrDefault(ChunkPos.asLong(x,z),List.of());}
    public boolean reservesChunk(int x,int z){return airspace.reservesChunk(x,z)||chunks.containsKey(ChunkPos.asLong(x,z)) || stops.stream().anyMatch(s->s.facility.footprint().intersectsChunk(x,z));}
    public Optional<AirApproachPlan.Range> airColumn(int x,int z){return airspace.column(x,z);}
    public List<String> nativeFlightPaths(){return airspace.nativePaths();}
    public boolean reserved(int x,int y,int z){
        var air=airspace.column(x,z);if(air.isPresent()&&y>=air.get().minY()&&y<=air.get().maxY())return true;
        boolean road=roads!=null&&roads.surface(x,z).isPresent();
        for (Track track:localAtChunk(x>>4,z>>4)) for(Vector p:track.samples){
            var mode=track.rail.getTransportMode();int radius=mode==TransportMode.AIRPLANE?19:10,below=mode==TransportMode.TRAIN?SUPPORT_DEPTH:4,above=mode==TransportMode.AIRPLANE?18:7;
            // A crossing retains its overhead deck/beam, while the road owns
            // its full clear column (including junction aprons and shoulders).
            if(mode==TransportMode.TRAIN&&road)below=2;
            if(Math.abs(p.x()-x-.5)<=radius&&Math.abs(p.z()-z-.5)<=radius&&y>=Math.floor(p.y())-below&&y<=Math.ceil(p.y())+above)return true;
        }
        return false;
    }
    public Optional<Column> column(int x,int z){
        double best=Double.POSITIVE_INFINITY;Vector near=null;
        for(Track track:localAtChunk(x>>4,z>>4))if(track.rail.getTransportMode()==TransportMode.TRAIN)for(Vector p:track.samples){double d=Math.hypot(p.x()-x-.5,p.z()-z-.5);if(d<best){best=d;near=p;}}
        if(near==null||best>9)return Optional.empty();
        boolean crossSection=Math.floorMod(x,16)<=1||Math.floorMod(z,16)<=1;
        boolean support=best>=7.5&&best<=8.5&&crossSection;
        boolean beam=best>3.5&&best<=8.5&&crossSection;
        if(best>3.5&&!beam)return Optional.empty();
        int y=(int)Math.floor(near.y());
        var road=roads==null?null:roads.surface(x,z).orElse(null);
        if(road!=null){
            if(y-2<=road.floorY()+RoadConstructionPlan.CLEARANCE+2)
                throw new IllegalStateException("Elevated railway infringes frozen road clearance at "+x+","+z+": rail="+y+", road="+road.floorY());
            // The regular crossbeam bridges this road. Never grow its pier
            // down through a perpendicular lane or a paved turning apron.
            support=false;
        }
        return Optional.of(new Column(y,(int)Math.round(best),support,beam));
    }
    public OptionalInt waterColumn(int x,int z){
        for(var track:atChunk(x>>4,z>>4))if(track.rail.getTransportMode()==TransportMode.BOAT)for(var p:track.samples)
            if(Math.hypot(p.x()-x-.5,p.z()-z-.5)<=3.25)return OptionalInt.of((int)Math.round(p.y()));
        return OptionalInt.empty();
    }
    public static RailInfrastructurePlan create(RoadConstructionPlan road, InfrastructurePlan facilities){
        return create(road,facilities,WaterwayPlan.empty(facilities));
    }
    public static RailInfrastructurePlan create(RoadConstructionPlan road, InfrastructurePlan facilities,WaterwayPlan waterways){
        var router=new RoadVehicleRoute(road);List<Stop> stops=new ArrayList<>();Map<String,Track> tracks=new TreeMap<>();
        for(var f:facilities.facilities())if(f.kind()==FacilityKind.RAIL_STATION||f.kind()==FacilityKind.METRO_STATION||f.kind()==FacilityKind.RAIL_DEPOT){
            BlockPos e=f.entrance();var direction=f.facing().getOpposite();
            Position entrance=new Position(e.getX(),f.groundY()+HEIGHT,e.getZ()),inside=entrance.offset(direction.getStepX()*28L,0,direction.getStepZ()*28L);
            Rail rail=MtrNativeAdapter.straight(inside,entrance,TransportMode.TRAIN,f.kind()!=FacilityKind.RAIL_DEPOT,f.kind()==FacilityKind.RAIL_DEPOT);
            Stop stop=new Stop(f.id(),f,inside,entrance,rail,f.kind()==FacilityKind.RAIL_DEPOT);stops.add(stop);put(tracks,rail);
        }
        stops.sort(Comparator.comparing(Stop::id));List<Stop> main=stops.stream().filter(s->s.facility.kind()==FacilityKind.RAIL_STATION).toList();
        List<Stop[]> pairs=new ArrayList<>();
        for(int i=1;i<main.size();i++)pairs.add(new Stop[]{main.get(i-1),main.get(i)});
        for(Stop stop:stops)if(stop.facility.kind()!=FacilityKind.RAIL_STATION){
            Stop nearest=main.stream().filter(s->s.facility.countryId()==stop.facility.countryId())
                    .min(Comparator.comparingLong(s->s.entrance.manhattanDistance(stop.entrance))).orElse(null);
            if(nearest!=null)pairs.add(new Stop[]{stop,nearest});
        }
        if(pairs.size()>MAX_LINKS)throw new IllegalStateException("Rail link budget exceeded");
        List<Link> links=new ArrayList<>();List<String> omissions=new ArrayList<>();
        for(Stop[] pair:pairs){Stop a=pair[0],b=pair[1];String id="mtr/"+UUID.nameUUIDFromBytes((a.id()+">"+b.id()).getBytes(StandardCharsets.UTF_8));
            var path=router.route(new Point((int)a.entrance.getX(),(int)a.entrance.getZ()),new Point((int)b.entrance.getX(),(int)b.entrance.getZ())).orElse(null);
            if(path==null){omissions.add(id+":disconnected_road_reservation");continue;}
            try{List<Rail> rails=RailCurvePlanner.fit(path,road,facilities,a,b);for(Rail rail:rails)put(tracks,rail);
                links.add(new Link(id,a.id(),b.id(),Math.max(1,path.distance()),rails.stream().map(Rail::getHexId).toList()));
            }catch(IllegalArgumentException rejected){omissions.add(id+":"+rejected.getMessage());}
        }
        List<Stop> airports=new ArrayList<>();List<AirportGeometry.Layout> airportLayouts=new ArrayList<>();
        for(var f:facilities.facilities())if(f.kind()==FacilityKind.AIRPORT){
            int preferred=AirportGeometry.preferredDirection(f,facilities);AirportGeometry.Layout layout=null;List<String> rejected=new ArrayList<>();
            for(int direction:new int[]{preferred,-preferred}){
                var candidate=AirportGeometry.layout(f,direction);var conflicts=AirApproachPlan.conflicts(candidate,facilities,tracks.values(),road);
                if(conflicts.isEmpty()){layout=candidate;break;}rejected.add(direction+":"+conflicts);
            }
            if(layout==null){omissions.add(f.id()+":no_clear_native_airport_approach:"+rejected);continue;}
            Position sidingStart=layout.sidingStart(),sidingEnd=layout.sidingEnd(),gateStart=layout.gateStart(),gateEnd=layout.gateEnd();
            Rail siding=MtrNativeAdapter.straight(sidingStart,sidingEnd,TransportMode.AIRPLANE,false,true),gate=MtrNativeAdapter.straight(gateStart,gateEnd,TransportMode.AIRPLANE,true,false);
            Stop stop=new Stop(f.id(),f,gateStart,gateEnd,gate,false);airports.add(stop);stops.add(stop);airportLayouts.add(layout);
            stops.add(new Stop("depot/"+f.id(),f,sidingStart,sidingEnd,siding,true));put(tracks,siding);put(tracks,gate);
            put(tracks,MtrNativeAdapter.straight(sidingEnd,gateStart,TransportMode.AIRPLANE,false,false));put(tracks,layout.runway());
        }
        airports.sort(Comparator.comparing(Stop::id));
        for(int i=1;i<airports.size();i++){var a=airports.get(i-1);var b=airports.get(i);String id="mtr/"+UUID.nameUUIDFromBytes(("flight:"+a.id()+">"+b.id()).getBytes(StandardCharsets.UTF_8));
            links.add(new Link(id,a.id(),b.id(),Math.max(1,a.entrance.manhattanDistance(b.entrance)),List.of()));}
        AirApproachPlan airspace=AirApproachPlan.create(airportLayouts,links);
        Set<String> ports=new TreeSet<>();waterways.connections().forEach(c->{ports.add(c.from());ports.add(c.to());});
        for(String id:ports){var f=facilities.facilities().stream().filter(p->p.id().equals(id)).findFirst().orElseThrow();var dock=WaterwayPlan.dock(f);var nativeRails=dock.rails();
            stops.add(new Stop(f.id(),f,dock.platformStart(),dock.platformEnd(),nativeRails.get(2),false));
            stops.add(new Stop("depot/"+f.id(),f,dock.sidingStart(),dock.sidingEnd(),nativeRails.getFirst(),true));nativeRails.forEach(r->put(tracks,r));
        }
        for(var connection:waterways.connections()){connection.rails().forEach(r->put(tracks,r));String id="mtr/"+UUID.nameUUIDFromBytes(("ferry:"+connection.from()+">"+connection.to()).getBytes(StandardCharsets.UTF_8));
            links.add(new Link(id,connection.from(),connection.to(),connection.distance(),connection.rails().stream().map(Rail::getHexId).toList()));}
        stops.sort(Comparator.comparing(Stop::id));
        String canonical=POLICY+"\n"+SingleTrackDispatch.POLICY+"\n"+road.fingerprint()+"\n"+facilities.fingerprint()+"\n"+waterways.fingerprint()+"\n"+links+"\n"+omissions+"\n"+String.join(",",tracks.keySet())+"\n"+airspace.nativePaths();
        try{return new RailInfrastructurePlan(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8))),stops,links,omissions,tracks,waterways,airspace,road);}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static void put(Map<String,Track> tracks,Rail rail){
        if(tracks.size()>=MAX_RAILS&&!tracks.containsKey(rail.getHexId()))throw new IllegalStateException("Rail segment budget exceeded");
        List<Vector> samples=new ArrayList<>();double length=rail.railMath.getLength();
        if(length>(rail.getTransportMode()==TransportMode.BOAT?WaterwayPlan.MAX_SPAN:256))throw new IllegalArgumentException("native_span_exceeds_bound");
        for(double p=0;p<length;p++)samples.add(rail.railMath.getPosition(p,false));samples.add(rail.railMath.getPosition(length,false));
        tracks.putIfAbsent(rail.getHexId(),new Track(rail,List.copyOf(samples)));
    }
    private static List<Rail> curves(List<Point> raw,RoadConstructionPlan road){
        List<Point> points=new ArrayList<>();for(Point p:raw){
            while(points.size()>=2){Point a=points.get(points.size()-2),b=points.getLast();if(a.x()==b.x()&&b.x()==p.x()||a.z()==b.z()&&b.z()==p.z())points.removeLast();else break;}points.add(p);
        }
        List<Rail> rails=new ArrayList<>();Position previous=elevated(points.getFirst(),road);
        for(int i=1;i<points.size()-1;i++){
            Point a=points.get(i-1),b=points.get(i),c=points.get(i+1);long before=distance(a,b),after=distance(b,c);
            if(before<2*RADIUS||after<2*RADIUS)throw new IllegalArgumentException("corner_needs_16_block_radius");
            Point first=new Point(b.x()+Integer.signum(a.x()-b.x())*RADIUS,b.z()+Integer.signum(a.z()-b.z())*RADIUS);
            Point second=new Point(b.x()+Integer.signum(c.x()-b.x())*RADIUS,b.z()+Integer.signum(c.z()-b.z())*RADIUS);
            Position entry=elevated(first,road),exit=elevated(second,road);straight(rails,previous,entry,road);
            Angle in=MtrNativeAdapter.heading(elevated(a,road),elevated(b,road)),out=MtrNativeAdapter.heading(elevated(b,road),elevated(c,road));
            rails.add(MtrNativeAdapter.rail(entry,in,exit,out.getOpposite(),TransportMode.TRAIN,false,false,false));previous=exit;
        }
        straight(rails,previous,elevated(points.getLast(),road),road);return List.copyOf(rails);
    }
    private static void straight(List<Rail> rails,Position from,Position to,RoadConstructionPlan road){
        if(from.equals(to))return;long length=from.manhattanDistance(new Position(to.getX(),from.getY(),to.getZ()));
        Position previous=from;for(long at=128;at<length;at+=128){
            Point p=new Point((int)(from.getX()+(to.getX()-from.getX())*at/length),(int)(from.getZ()+(to.getZ()-from.getZ())*at/length));
            Position next=elevated(p,road);rails.add(MtrNativeAdapter.straight(previous,next,TransportMode.TRAIN,false,false));previous=next;
        }rails.add(MtrNativeAdapter.straight(previous,to,TransportMode.TRAIN,false,false));
    }
    private static Position elevated(Point p,RoadConstructionPlan road){return new Position(p.x(),(long)Math.ceil(road.surface(p.x(),p.z()).orElseThrow().surfaceY())+HEIGHT-1,p.z());}
    private static long distance(Point a,Point b){return Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());}
}
