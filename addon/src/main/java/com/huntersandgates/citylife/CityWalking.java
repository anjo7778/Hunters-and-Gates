package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Physical walking consumes the frozen road path while its ticket retains the only progress record. */
final class CityWalking {
    private CityWalking(){}
    static Vec3 waypoint(ServerLevel level,Mob body,TransportState.Trip ticket,Vec3 destination){
        var state=TransportService.state(level.getServer());var route=state==null?null:state.route(ticket.currentRoute());
        if(route==null||route.mode()!=TransportState.Mode.WALK)return destination;
        if(TransportState.growthWalk(route))return com.huntersandgates.transport.service.GrowthWalking.waypoint(level,body,ticket);
        var path=TransportService.roadPath(level,route);double along,distance;
        Vec3 next=destination;
        if(path!=null){
            distance=Math.max(1,path.distance());
            along=path.project(body.getX(),body.getZ(),ticket.elapsed()*distance/Math.max(1,route.duration()));
            var point=path.sample(Math.min(path.distance(),along+10),5.5);
            next=new Vec3(point.x(),point.y(),point.z());
        }else{
            // Native integration fixtures or a non-road local path still require the actual body.
            var from=InfrastructureServer.facility(level,route.origin()).orElse(null);
            Vec3 start=from==null?body.position():Vec3.atBottomCenterOf(from.entrance());
            Vec3 delta=destination.subtract(start);distance=Math.max(1,delta.length());
            along=Math.clamp(body.position().subtract(start).dot(delta)/distance,0,distance);
        }
        state.observeWalking(ticket.actor(),ticket.id(),(long)(Math.max(0,along)*route.duration()/distance),TransportService.clock(level.getServer()));
        return next;
    }
}
