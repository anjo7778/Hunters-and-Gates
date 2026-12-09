package com.huntersandgates.test.city;

import com.huntersandgates.city.infrastructure.NativeParkingEndpoint;
import com.huntersandgates.city.infrastructure.NativeStorefrontEndpoint;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/** Finite geometric hypotheses from already observed lots and doors.
 * Reads no blocks and grants no parking, road or walking approval. */
final class NativeRegionalParkingCandidates {
    static final int MAX_PER_ROLE=32,MAX_SIDES=64;
    private static final int[] OFFSETS={7,8,4,11};
    private static final int[][] INWARD={{0,0},{0,1},{1,0},{1,1},{0,2},{2,0},{1,2},{2,1}};
    enum Role { SOURCE, RECEIVING }
    record Side(ChunkPos parking,ChunkPos road) {
        Side {
            if(Math.abs(parking.x-road.x)+Math.abs(parking.z-road.z)!=1)
                throw new IllegalArgumentException("A parking hypothesis requires its original cardinal road");
        }
    }
    record Candidate(Role role,Side side,NativeStorefrontEndpoint doorway,Point service,Point berth) {
        Map<String,Object> receipt(){
            var row=new LinkedHashMap<String,Object>();row.put("role",role.name());
            row.put("parking_chunk",List.of(side.parking.x,side.parking.z));
            row.put("original_road_chunk",List.of(side.road.x,side.road.z));
            row.put("service_hypothesis",List.of(service.x(),service.z()));
            row.put("berth_hypothesis",List.of(berth.x(),berth.z()));
            if(doorway!=null){
                var door=doorway.entrance();row.put("observed_storefront",doorway.facilityId());
                row.put("observed_doorway",List.of(door.getX(),door.getY(),door.getZ()));
                row.put("horizontal_door_distance_squared",distanceSquared(service,door));
            }
            return row;
        }
    }
    private record Pair(Point service,Point berth) {}
    private NativeRegionalParkingCandidates(){}
    private static List<Candidate> bounded(List<List<Candidate>> groups,Set<Pair> seen){
        var result=new ArrayList<Candidate>();int variants=groups.stream().mapToInt(List::size).max().orElse(0);
        for(int index=0;index<variants&&result.size()<MAX_PER_ROLE;index++)for(var group:groups){
            if(result.size()>=MAX_PER_ROLE)break;
            if(index<group.size()){
                var candidate=group.get(index);
                if(seen.add(new Pair(candidate.service,candidate.berth)))result.add(candidate);
            }
        }
        return List.copyOf(result);
    }
    private static Point berth(Side side,int offset){
        int dx=side.road.x-side.parking.x,dz=side.road.z-side.parking.z;
        return new Point(dx==0?side.parking.getMinBlockX()+offset:side.road.getMinBlockX()+(dx<0?8:7),
                dz==0?side.parking.getMinBlockZ()+offset:side.road.getMinBlockZ()+(dz<0?8:7));
    }
    static List<Point> stencil(ChunkPos parking,BlockPos door){
        int x=Math.clamp(door.getX(),parking.getMinBlockX(),parking.getMaxBlockX());
        int z=Math.clamp(door.getZ(),parking.getMinBlockZ(),parking.getMaxBlockZ());
        int inwardX=x<parking.getMinBlockX()+8?1:-1,inwardZ=z<parking.getMinBlockZ()+8?1:-1;
        var points=new LinkedHashSet<Point>();
        for(var offset:INWARD)points.add(new Point(Math.clamp(x+inwardX*offset[0],parking.getMinBlockX(),parking.getMaxBlockX()),
                Math.clamp(z+inwardZ*offset[1],parking.getMinBlockZ(),parking.getMaxBlockZ())));
        return List.copyOf(points);
    }
    private static long boxDistanceSquared(ChunkPos parking,BlockPos door){
        long x=Math.max(0L,Math.max((long)parking.getMinBlockX()-door.getX(),(long)door.getX()-parking.getMaxBlockX()));
        long z=Math.max(0L,Math.max((long)parking.getMinBlockZ()-door.getZ(),(long)door.getZ()-parking.getMaxBlockZ()));
        return x*x+z*z;
    }
    private static long distanceSquared(Point point,BlockPos door){
        long x=(long)point.x()-door.getX(),z=(long)point.z()-door.getZ();return x*x+z*z;
    }
    private static long manhattan(Point a,Point b){return Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());}
    /** At most32 native calls per role; groups receive a variant in turn.
     * Exact duplicates share the SOURCE hypothesis and are never re-probed. */
    static List<Candidate> select(List<Side> sides,List<NativeStorefrontEndpoint> doors){
        if(sides.size()>MAX_SIDES||doors.size()>16)throw new IllegalArgumentException("Unbounded native candidate inputs");
        var byLot=new LinkedHashMap<ChunkPos,List<Side>>();
        for(var side:sides)byLot.computeIfAbsent(side.parking,ignored->new ArrayList<>()).add(side);
        var balancedSides=new ArrayList<Side>();
        for(int index=0;index<4;index++)for(var group:byLot.values())if(index<group.size())balancedSides.add(group.get(index));
        var sourceGroups=new ArrayList<List<Candidate>>();var receivingGroups=new ArrayList<List<Candidate>>();
        for(var side:balancedSides){
            var source=new ArrayList<Candidate>();
            for(int offset:OFFSETS){
                int dx=side.road.x-side.parking.x,dz=side.road.z-side.parking.z;
                int x=dx<0?side.parking.getMinBlockX()+1:dx>0?side.parking.getMaxBlockX()-1:side.parking.getMinBlockX()+offset;
                int z=dz<0?side.parking.getMinBlockZ()+1:dz>0?side.parking.getMaxBlockZ()-1:side.parking.getMinBlockZ()+offset;
                source.add(new Candidate(Role.SOURCE,side,null,new Point(x,z),berth(side,offset)));
            }
            sourceGroups.add(source);
            var nearest=doors.stream().min(Comparator.comparingLong((NativeStorefrontEndpoint d)->boxDistanceSquared(side.parking,d.entrance()))
                    .thenComparing(NativeStorefrontEndpoint::facilityId)).orElse(null);
            if(nearest==null||boxDistanceSquared(side.parking,nearest.entrance())>24L*24)continue;
            var projected=stencil(side.parking,nearest.entrance());
            var rankedBerths=new ArrayList<List<Point>>();
            for(var service:projected){
                var options=new ArrayList<Point>();for(int offset:OFFSETS)options.add(berth(side,offset));
                options.sort(Comparator.comparingLong(b->manhattan(service,b)));rankedBerths.add(options);
            }
            var receiving=new ArrayList<Candidate>();
            // Each finite point gets its nearest original berth before another
            // berth is tried at an earlier point. No parking-column scan.
            for(int bi=0;bi<OFFSETS.length;bi++)for(int pi=0;pi<projected.size();pi++){
                var service=projected.get(pi);var berth=rankedBerths.get(pi).get(bi);
                if(distanceSquared(service,nearest.entrance())<=24L*24
                        &&manhattan(service,berth)<NativeParkingEndpoint.MAX_CONNECTOR)
                    receiving.add(new Candidate(Role.RECEIVING,side,nearest,service,berth));
            }
            if(!receiving.isEmpty())receivingGroups.add(receiving);
        }
        var seen=new HashSet<Pair>();var source=bounded(sourceGroups,seen);var receiving=bounded(receivingGroups,seen);
        var result=new ArrayList<Candidate>();
        for(int i=0;i<Math.max(source.size(),receiving.size());i++){
            if(i<source.size())result.add(source.get(i));if(i<receiving.size())result.add(receiving.get(i));
        }
        return List.copyOf(result);
    }
}
