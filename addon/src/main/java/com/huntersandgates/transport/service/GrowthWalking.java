package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureGrowthPlanner;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.TransportState.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A commissioned expansion joins its original stop by a saved pedestrian
 * link. The frozen vehicle graph remains the owner of every vehicle route;
 * this final walking leg can finish only through observed native arrival. */
public final class GrowthWalking {
    private static final String PREFIX="road/growth-walk/";
    private GrowthWalking(){}

    static InfrastructurePlan.Facility ensure(ServerLevel level,TransportState state,InfrastructurePlan plan,
                                               InfrastructurePlan.Facility endpoint){
        if(!endpoint.municipalExpansionLot())return endpoint;
        var reservation=plan.growthReservation(endpoint.id()).orElse(null);
        if(reservation==null||!commissioned(level,plan,reservation))return null;
        var anchor=plan.facility(reservation.anchor()).orElse(null);
        var path=InfrastructureGrowthPlanner.pedestrianPath(level,reservation).orElse(null);
        if(anchor==null||path==null||path.size()<2||distance(path)>192)return null;
        for(boolean reverse:List.of(false,true)){
            var points=new ArrayList<>(path);if(reverse)Collections.reverse(points);
            String origin=reverse?endpoint.id():anchor.id(),destination=reverse?anchor.id():endpoint.id();
            var route=route(reservation,origin,destination,points);
            if(state.routes.size()>=TransportState.MAX_ROUTES&&state.route(route.id())==null)return null;
            state.register(route);
        }
        return anchor;
    }

    private static Route route(InfrastructurePlan.GrowthReservation reservation,String origin,String destination,List<BlockPos> points){
        var refs=references(reservation.fingerprint(),points);String proof=proof(origin,destination,refs);
        long length=distance(points);
        return new Route(id(proof),origin,destination,Mode.WALK,reservation.facility().countryId(),length,0,
                Math.max(1,(length+3)/4),1,ServiceStatus.READY,proof,refs);
    }
    private static String id(String proof){return PREFIX+UUID.nameUUIDFromBytes(proof.getBytes(StandardCharsets.UTF_8));}
    private static String proof(String from,String to,List<String> refs){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((from+">"+to+"\n"+String.join("\n",refs)).getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static long distance(List<BlockPos> points){
        long result=0;for(int i=1;i<points.size();i++)result+=points.get(i-1).distManhattan(points.get(i));return result;
    }
    private static List<String> references(String reservation,List<BlockPos> points){
        var refs=new ArrayList<String>();refs.add("growth/"+reservation);var cells=new TreeSet<String>();
        // Every stored step is adjacent; its two endpoint cells include
        // every closure it can cross, including a boundary between cells.
        for(var p:points)cells.add(RoadVehicleRoute.cell(p.getX(),p.getZ()));
        refs.addAll(cells);
        for(int i=0;i<points.size();i++){var p=points.get(i);refs.add("walk/"+i+"/"+p.getX()+"/"+p.getY()+"/"+p.getZ());}
        return List.copyOf(refs);
    }
    private static boolean commissioned(ServerLevel level,InfrastructurePlan plan,InfrastructurePlan.GrowthReservation reservation){
        var city=CityLifeService.state(level.getServer());var project=city==null?null:city.development(reservation.facility().id());
        var anchor=city==null?null:city.property(reservation.anchor());
        return city!=null&&city.infrastructureFingerprint().equals(plan.fingerprint())&&project!=null&&project.commissioned()
                &&anchor!=null&&!anchor.locked()&&anchor.renter()==null
                &&anchor.owner().equals(com.huntersandgates.citylife.CityLifeState.Owner.publicOwner(reservation.facility().countryId()))
                &&reservation.fingerprint().equals(project.reservationFingerprint())
                &&InfrastructureServer.isReady(level,reservation.facility().id())&&InfrastructureServer.isReady(level,reservation.anchor());
    }

    /** Reopen the exact saved link, never another newly found path. Native
     * block and chunk proofs are rechecked without loading distant terrain. */
    private static List<BlockPos> path(ServerLevel level,Route route){
        if(!TransportState.growthWalk(route))return List.of();
        var plan=InfrastructureServer.planFor(level).orElse(null);if(plan==null)return List.of();
        var from=plan.growthReservation(route.origin()).orElse(null);
        var to=plan.growthReservation(route.destination()).orElse(null);
        if((from==null)==(to==null))return List.of();
        var reservation=from==null?to:from;boolean reverse=from!=null;
        var anchor=plan.facility(reservation.anchor()).orElse(null);
        var road=RoadConstructionServer.planFor(level).orElse(null);
        if(anchor==null||!commissioned(level,plan,reservation)
                ||!reservation.anchor().equals(reverse?route.destination():route.origin())
                ||route.country()!=reservation.facility().countryId()
                ||road==null||!road.fingerprint().equals(reservation.roadFingerprint()))return List.of();
        try{
            var points=new ArrayList<BlockPos>();
            for(String ref:route.roadEdges())if(ref.startsWith("walk/")){
                String[] parts=ref.split("/",-1);
                if(parts.length!=5||Integer.parseInt(parts[1])!=points.size())return List.of();
                points.add(new BlockPos(Integer.parseInt(parts[2]),Integer.parseInt(parts[3]),Integer.parseInt(parts[4])));
            }
            if(points.size()<2||points.size()>193||distance(points)!=route.distance()
                    ||!points.getFirst().equals(reverse?reservation.facility().entrance():anchor.entrance())
                    ||!points.getLast().equals(reverse?anchor.entrance():reservation.facility().entrance())
                    ||!references(reservation.fingerprint(),points).equals(route.roadEdges()))return List.of();
            String proof=proof(route.origin(),route.destination(),route.roadEdges());
            String routeId=route.id().startsWith("rescue/")?route.id().substring(7):route.id();
            if(!proof.equals(route.verification())||!id(proof).equals(routeId))return List.of();
            for(int i=0;i<points.size();i++){
                var p=points.get(i);
                if(i>0&&(Math.abs(p.getY()-points.get(i-1).getY())>1
                        ||Math.abs(p.getX()-points.get(i-1).getX())+Math.abs(p.getZ()-points.get(i-1).getZ())!=1))return List.of();
                if(p.equals(reservation.facility().entrance())){if(!clearFeet(level,p))return List.of();continue;}
                var column=road.surface(p.getX(),p.getZ()).orElse(null);
                var shoulder=reservation.facility().entrance().relative(reservation.facility().facing()).below();
                var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
                boolean actual=column!=null&&(p.equals(shoulder)
                        ?chunk!=null&&chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                            &&road.fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF))
                            &&com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(chunk,p.getX(),p.getZ(),column)
                        :RoadConstructionServer.traversableLoaded(level,p.getX(),p.getZ()));
                if(column==null||p.getY()!=column.floorY()+1||!actual
                        ||RoadConstructionServer.checkpointFor(level).filter(s->s.completed(p.getX()>>4,p.getZ()>>4)).isEmpty())return List.of();
            }
            return List.copyOf(points);
        }catch(IllegalArgumentException malformed){return List.of();}
    }
    private static boolean clearFeet(ServerLevel level,BlockPos p){
        var box=new AABB(p.getX()+.2,p.getY(),p.getZ()+.2,p.getX()+.8,p.getY()+1.95,p.getZ()+.8);
        return level.hasChunkAt(p)&&level.hasChunkAt(p.below())&&level.hasChunkAt(p.above())
                &&level.getWorldBorder().isWithinBounds(p)&&level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP)
                &&level.noCollision(box)&&!level.containsAnyLiquid(box);
    }
    public static boolean ready(ServerLevel level,Route route){return !path(level,route).isEmpty();}

    /** Every elapsed unit is projected from the original body's position.
     * A blocked, changed or unloaded link holds its ticket and its native body. */
    public static Vec3 waypoint(ServerLevel level,Mob body,Trip ticket){
        var state=TransportService.state(level.getServer());var route=state==null?null:state.route(ticket.currentRoute());
        var points=route==null?List.<BlockPos>of():path(level,route);
        if(points.isEmpty()){body.getNavigation().stop();return body.position();}
        double previous=ticket.elapsed()*(double)route.distance()/Math.max(1,route.duration());
        double along=previous,best=Double.POSITIVE_INFINITY,walked=0;
        for(int i=1;i<points.size();i++){
            var a=Vec3.atBottomCenterOf(points.get(i-1));var b=Vec3.atBottomCenterOf(points.get(i));
            var delta=b.subtract(a);double length=points.get(i-1).distManhattan(points.get(i));
            if(walked+length>=previous-4&&walked<=previous+96){
                double t=Math.clamp(body.position().subtract(a).dot(delta)/delta.lengthSqr(),0,1);
                double separation=body.position().distanceToSqr(a.add(delta.scale(t)));
                if(separation<best){best=separation;along=walked+t*length;}
            }
            walked+=length;
        }
        state.observeWalking(ticket.actor(),ticket.id(),(long)(Math.max(0,along)*route.duration()/Math.max(1,route.distance())),TransportService.clock(level.getServer()));
        double next=Math.min(route.distance(),along+8);walked=0;
        for(int i=1;i<points.size();i++){
            walked+=points.get(i-1).distManhattan(points.get(i));
            if(walked>=next)return Vec3.atBottomCenterOf(points.get(i));
        }
        return Vec3.atBottomCenterOf(points.getLast());
    }
}
