package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.mtr.core.data.TransportMode;

/** Physical observation through existing FULL generation only. No direct construction call or readiness grant. */
final class NativeElevatedCrossingProof {
    private static final int MAX_CANDIDATES=65_536;
    record Sample(BlockPos road,int railY){}
    private NativeElevatedCrossingProof(){}
    static Sample select(ServerLevel level,BlockPos near){
        var roads=RoadConstructionServer.planFor(level).orElseThrow();
        var rail=RailInfrastructureServer.planFor(level).orElseThrow();
        var facilities=InfrastructureServer.planFor(level).orElseThrow();
        int candidates=0;
        for(var track:rail.tracks().stream().filter(t->t.rail().getTransportMode()==TransportMode.TRAIN)
                .sorted(Comparator.comparingDouble((com.huntersandgates.transport.service.RailInfrastructurePlan.Track t)->distance(t,near)).thenComparing(t->t.rail().getHexId())).toList()){
            for(var point:track.samples())for(int dz=-4;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){
                if(++candidates>MAX_CANDIDATES)throw new IllegalStateException("No actual road/rail crossing within the original bounded native track search");
                int x=(int)Math.floor(point.x())+dx,z=(int)Math.floor(point.z())+dz;
                var road=roads.surface(x,z).orElse(null);
                if(road==null||road.shoulder()||road.slab()||road.distanceFromCenter()!=2||facilities.reservesChunk(x>>4,z>>4))continue;
                var column=rail.column(x,z).orElse(null);
                if(column==null||column.support()||column.beam()||column.distance()>2
                        ||column.y()-2<=road.floorY()+RoadConstructionPlan.CLEARANCE+2)continue;
                return new Sample(new BlockPos(x,road.floorY(),z),column.y());
            }
        }
        throw new IllegalStateException("Native geographic construction has no elevated road/rail crossing to verify");
    }
    private static double distance(com.huntersandgates.transport.service.RailInfrastructurePlan.Track track,BlockPos near){
        var points=track.samples();if(points.isEmpty())return Double.POSITIVE_INFINITY;double best=Double.POSITIVE_INFINITY;
        for(var p:List.of(points.getFirst(),points.get(points.size()/2),points.getLast()))best=Math.min(best,Math.hypot(p.x()-near.getX(),p.z()-near.getZ()));
        return best;
    }
    static Map<String,Object> observe(ServerLevel level,Sample sample)throws Exception{
        var roads=RoadConstructionServer.planFor(level).orElseThrow();
        var rail=RailInfrastructureServer.planFor(level).orElseThrow();
        var at=sample.road();
        // FULL is the ordinary canonical transaction, never a direct builder invocation.
        var chunk=level.getChunk(at.getX()>>4,at.getZ()>>4);
        require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF)),"Missing original committed FEATURES transaction");
        require(chunk.hasData(RoadConstructionServer.CHUNK_PROOF)&&roads.fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)),"Road is missing its exact original construction owner");
        require(chunk.hasData(RailInfrastructureServer.CHUNK_PROOF)&&rail.fingerprint().equals(chunk.getData(RailInfrastructureServer.CHUNK_PROOF)),"Rail is missing its exact original construction owner");
        var column=rail.column(at.getX(),at.getZ()).orElseThrow();
        require(column.y()==sample.railY()&&!column.support()&&!column.beam(),"Crossing changed its original pier-free native geometry");
        var state=level.getBlockState(at);var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        var layers=state.getBlock().getStateDefinition().getProperty("layers");
        require("roads:asphalt".equals(id)&&layers instanceof IntegerProperty property&&state.getValue(property)==16,"Crossing requires actual full native asphalt");
        var digest=MessageDigest.getInstance("SHA-256");
        for(int y=at.getY();y<=sample.railY()+6;y++){
            var pos=new BlockPos(at.getX(),y,at.getZ());var block=level.getBlockState(pos);
            if(y>at.getY()&&y<=at.getY()+RoadConstructionPlan.CLEARANCE)require(block.isAir(),"A rail support or other block obstructs actual driving clearance");
            if(y==sample.railY()-2)require(block.is(Blocks.GRAY_CONCRETE),"Original elevated railway bottom deck is absent");
            if(y==sample.railY()-1)require(block.is(Blocks.SMOOTH_STONE),"Original elevated railway upper deck is absent");
            if(y>=sample.railY())require(block.isAir(),"Actual native railway body clearance is obstructed");
            digest.update((pos.toShortString()+"="+block+"\n").getBytes(StandardCharsets.UTF_8));
        }
        var result=new LinkedHashMap<String,Object>();
        result.put("name","actual_original_rail_road_crossing_constructed");
        result.put("road_sample",List.of(at.getX(),at.getY(),at.getZ()));result.put("rail_y",sample.railY());
        result.put("road_plan",roads.fingerprint());result.put("rail_plan",rail.fingerprint());
        result.put("asphalt_layers",16);result.put("driving_clearance",RoadConstructionPlan.CLEARANCE);
        result.put("rail_clearance",7);result.put("support_pier_in_road",false);
        result.put("block_sha256",HexFormat.of().formatHex(digest.digest()));
        return Collections.unmodifiableMap(result);
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
