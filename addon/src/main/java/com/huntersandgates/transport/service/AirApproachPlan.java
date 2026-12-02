package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import java.util.*;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.mtr.core.data.*;
import org.mtr.core.path.SidingPathFinder;
import org.mtr.core.tool.Vector;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Exact native low-altitude paths. Virtual flight rails are never added to the native ground graph. */
public final class AirApproachPlan {
    // The reviewed A320 mesh is 33.875 m wide and 37.6875 m long. The envelope
    // also covers pitch, the model's 3.5 m vertical offset, tail and sampling margin.
    public static final int RADIUS=22, BELOW=8, ABOVE=22, MAX_SAMPLES=100_000, MAX_CHUNKS=16_384;
    public record Range(int minY,int maxY){public Range{if(minY>maxY)throw new IllegalArgumentException("Inverted air clearance");}}
    private record Sample(double x,double y,double z,int minimum){}
    private final Map<Long,Range[]> byChunk;
    private final List<String> nativePaths;
    private static final class Bounds{
        final int[] min=new int[256],max=new int[256];
        Bounds(){Arrays.fill(min,Integer.MAX_VALUE);Arrays.fill(max,Integer.MIN_VALUE);}
    }
    private AirApproachPlan(List<Sample> samples,List<String> nativePaths){
        if(samples.size()>MAX_SAMPLES)throw new IllegalArgumentException("Airport approach sample budget exceeded");
        Map<Long,Bounds> index=new HashMap<>();
        for(var p:samples){
            int low=Math.max(p.minimum,(int)Math.floor(p.y)-BELOW),high=Math.min(319,(int)Math.ceil(p.y)+ABOVE);if(low>high)continue;
            int minX=(int)Math.ceil(p.x-RADIUS-.5),maxX=(int)Math.floor(p.x+RADIUS-.5),minZ=(int)Math.ceil(p.z-RADIUS-.5),maxZ=(int)Math.floor(p.z+RADIUS-.5);
            for(int cz=minZ>>4;cz<=maxZ>>4;cz++)for(int cx=minX>>4;cx<=maxX>>4;cx++){
                Bounds bounds=index.computeIfAbsent(ChunkPos.asLong(cx,cz),k->new Bounds());
                if(index.size()>MAX_CHUNKS)throw new IllegalArgumentException("Airport approach chunk budget exceeded");
                for(int z=Math.max(minZ,cz*16);z<=Math.min(maxZ,cz*16+15);z++)for(int x=Math.max(minX,cx*16);x<=Math.min(maxX,cx*16+15);x++){
                    int cell=(z&15)*16+(x&15);bounds.min[cell]=Math.min(bounds.min[cell],low);bounds.max[cell]=Math.max(bounds.max[cell],high);
                }
            }
        }
        // Frozen 16×16 columns make world-generation guards constant-time per block.
        Map<Long,Range> shared=new HashMap<>();Map<Long,Range[]> frozen=new HashMap<>();
        index.forEach((chunk,bounds)->{Range[] columns=new Range[256];for(int i=0;i<256;i++)if(bounds.min[i]<=bounds.max[i]){
            final int low=bounds.min[i],high=bounds.max[i];columns[i]=shared.computeIfAbsent(((long)low<<32)|(high&0xffffffffL),key->new Range(low,high));
        }frozen.put(chunk,columns);});
        byChunk=Map.copyOf(frozen);this.nativePaths=List.copyOf(nativePaths);
    }
    public static AirApproachPlan empty(){return new AirApproachPlan(List.of(),List.of());}
    public List<String> nativePaths(){return nativePaths;}
    public int reservedChunkCount(){return byChunk.size();}
    public boolean reservesChunk(int x,int z){return byChunk.containsKey(ChunkPos.asLong(x,z));}
    public Optional<Range> column(int x,int z){
        Range[] columns=byChunk.get(ChunkPos.asLong(x>>4,z>>4));return columns==null?Optional.empty():Optional.ofNullable(columns[(z&15)*16+(x&15)]);
    }
    /** Exact native QUADRATIC climb geometry, confirmed against SidingPathFinder in create(). */
    public static Rail climb(AirportGeometry.Layout layout){
        var heading=MtrNativeAdapter.heading(layout.gateEnd(),layout.runwayEnd());long rise=AirportGeometry.CRUISE_ALTITUDE-layout.runwayEnd().getY();
        Position cruise=layout.runwayEnd().offset(layout.direction()*rise*4, rise,0);
        return MtrNativeAdapter.rail(layout.runwayEnd(),heading,cruise,heading.getOpposite(),TransportMode.AIRPLANE,false,false,false);
    }
    public static List<String> conflicts(AirportGeometry.Layout layout,InfrastructurePlan facilities,Collection<RailInfrastructurePlan.Track> tracks){
        var rail=climb(layout);Set<String> conflicts=new TreeSet<>();double length=rail.railMath.getLength();
        var first=rail.railMath.getPosition(0,false);var last=rail.railMath.getPosition(length,false);
        double left=Math.min(first.x(),last.x())-RADIUS,right=Math.max(first.x(),last.x())+RADIUS,top=first.z()-RADIUS,bottom=first.z()+RADIUS;
        var nearby=facilities.facilities().stream().filter(f->!f.id().equals(layout.facility().id())&&f.footprint().minX()<=right&&f.footprint().maxX()>=left&&f.footprint().minZ()<=bottom&&f.footprint().maxZ()>=top).toList();
        var nearbyTracks=tracks.stream().filter(t->{if(t.rail().getTransportMode()!=TransportMode.TRAIN)return false;var a=t.samples().getFirst();var b=t.samples().getLast();
            return Math.min(a.x(),b.x())-256<=right&&Math.max(a.x(),b.x())+256>=left&&Math.min(a.z(),b.z())-256<=bottom&&Math.max(a.z(),b.z())+256>=top;}).toList();
        for(double at=0;at<=length;at+=1){var p=rail.railMath.getPosition(at,false);if(p.y()-BELOW>=320)continue;
            int min=Math.max(layout.facility().groundY()+1,(int)Math.floor(p.y())-BELOW),max=(int)Math.ceil(p.y())+ABOVE;
            for(var f:nearby)if(f.footprint().minX()<=p.x()+RADIUS&&f.footprint().maxX()>=p.x()-RADIUS
                    &&f.footprint().minZ()<=p.z()+RADIUS&&f.footprint().maxZ()>=p.z()-RADIUS&&f.minimumY()<=max&&f.maximumY()>=min)conflicts.add(f.id());
            for(var track:nearbyTracks)for(var point:track.samples()){
                if(Math.abs(point.x()-p.x())<=RADIUS+10&&Math.abs(point.z()-p.z())<=RADIUS+10&&point.y()+7>=min&&point.y()-2<=max){conflicts.add("elevated_rail/"+track.rail().getHexId());break;}
            }
        }
        return List.copyOf(conflicts);
    }
    public static List<String> conflicts(AirportGeometry.Layout layout,InfrastructurePlan facilities,Collection<RailInfrastructurePlan.Track> tracks,RoadConstructionPlan roads){
        List<String> fixed=conflicts(layout,facilities,tracks);if(!fixed.isEmpty())return fixed;
        Rail rail=climb(layout);Map<Long,Optional<RoadConstructionPlan.Column>> columns=new HashMap<>();
        for(double at=0;at<=rail.railMath.getLength();at+=1){var p=rail.railMath.getPosition(at,false);
            int min=Math.max(layout.facility().groundY()+1,(int)Math.floor(p.y())-BELOW);
            if(min>RoadConstructionPlan.MAX_GRADE+7)continue;
            for(int z=(int)Math.floor(p.z())-RADIUS;z<=(int)Math.ceil(p.z())+RADIUS;z++)for(int x=(int)Math.floor(p.x())-RADIUS;x<=(int)Math.ceil(p.x())+RADIUS;x++){
                long key=BlockPos.asLong(x,0,z);var column=columns.get(key);
                if(column==null){column=roads.surface(x,z);columns.put(key,column);if(columns.size()>100_000)throw new IllegalArgumentException("Road/air approach comparison budget exceeded");}
                if(column.isPresent()&&column.get().surfaceY()+7>=min&&column.get().surfaceY()-2<=p.y()+ABOVE)return List.of("road_clearance/"+x+"/"+z);
            }
        }
        return List.of();
    }
    public static AirApproachPlan create(List<AirportGeometry.Layout> layouts,List<RailInfrastructurePlan.Link> links){
        if(layouts.size()<2)return empty();
        ClientData data=new ClientData();Map<String,Platform> platforms=new HashMap<>();Map<String,AirportGeometry.Layout> airports=new HashMap<>();
        for(var airport:layouts){var a=airport.gateStart();var b=airport.gateEnd();
            data.rails.add(MtrNativeAdapter.straight(a,b,TransportMode.AIRPLANE,true,false));data.rails.add(airport.runway());
            var platform=new Platform(a,b,TransportMode.AIRPLANE,data);data.platforms.add(platform);platforms.put(airport.facility().id(),platform);airports.put(airport.facility().id(),airport);
        }
        data.sync();Map<String,Rail> nativeRails=new TreeMap<>();
        for(var link:links)if(platforms.containsKey(link.from())&&platforms.containsKey(link.to()))for(int direction=0;direction<2;direction++){
            var from=platforms.get(direction==0?link.from():link.to());var to=platforms.get(direction==0?link.to():link.from());
            var pending=new ObjectArrayList<SidingPathFinder<Station,Platform,Station,Platform>>();pending.add(new SidingPathFinder<>(data,from,to,0));
            var path=new ObjectArrayList<PathData>();boolean[] done={false},failed={false};
            for(int i=0;i<128&&!done[0]&&!failed[0];i++)SidingPathFinder.findPathTick(path,pending,AirportGeometry.CRUISE_ALTITUDE,()->done[0]=true,(a,b)->failed[0]=true);
            if(!done[0]||failed[0])throw new IllegalArgumentException("Native airport approach cannot connect "+link.id());
            for(var entry:path){Rail rail=entry.getRail();if(!data.railIdMap.containsKey(rail.getHexId()))nativeRails.putIfAbsent(rail.getHexId(),rail);}
        }
        List<Sample> samples=new ArrayList<>();Map<String,AirportGeometry.Layout> expected=new HashMap<>();for(var airport:layouts)expected.put(climb(airport).getHexId(),airport);
        for(var entry:nativeRails.entrySet()){
            var rail=entry.getValue();double length=rail.railMath.getLength();boolean low=false;
            if(rail.railMath.getPosition(0,false).y()-BELOW>=320&&rail.railMath.getPosition(length,false).y()-BELOW>=320)continue;
            var airport=expected.get(entry.getKey());if(airport==null)throw new IllegalArgumentException("Native flight added an unreviewed low-altitude curve");
            for(double at=0;at<=length;at+=1){var p=rail.railMath.getPosition(at,false);if(p.y()-BELOW>=320)continue;low=true;
                // The native eased takeoff/landing begins at the paved runway; its floor remains intact.
                int minimum=airport.facility().groundY()+1;
                samples.add(new Sample(p.x(),p.y(),p.z(),minimum));if(samples.size()>MAX_SAMPLES)throw new IllegalArgumentException("Native approach exceeds bounded sample budget");
            }
            if(low)expected.remove(entry.getKey());
        }
        if(!expected.isEmpty())throw new IllegalArgumentException("Native flight omitted an admitted runway approach");
        return new AirApproachPlan(samples,new ArrayList<>(nativeRails.keySet()));
    }
}
