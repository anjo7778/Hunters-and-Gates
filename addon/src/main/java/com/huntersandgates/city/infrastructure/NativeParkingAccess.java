package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Public permission remains in CityLife; physical admission remains in the
 * infrastructure owner. The immutable native evidence grants neither alone. */
public final class NativeParkingAccess {
    private NativeParkingAccess(){}
    public static boolean permission(ServerLevel level,InfrastructurePlan.Facility facility){
        if(facility==null||!facility.nativeParking()||!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);var city=CityLifeService.state(level.getServer());
        if(plan==null||!plan.nativePlan()||city==null||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ||plan.facility(facility.id()).filter(facility::equals).isEmpty())return false;
        var p=city.property(facility.id());return p!=null&&p.kind().equals("PARKING")&&p.country()==facility.countryId()
                &&p.city()==facility.cityId()&&p.address().equals(facility.address())
                &&p.owner().equals(CityLifeState.Owner.publicOwner(facility.countryId()))&&!p.locked()&&p.renter()==null;
    }
    public static boolean ready(ServerLevel level,InfrastructurePlan.Facility facility){
        return permission(level,facility)&&InfrastructureServer.isReady(level,facility.id());
    }
    public static boolean atService(ServerPlayer player,InfrastructurePlan.Facility facility){
        return atConnector(player,facility)&&player.distanceToSqr(facility.servicePosition())<=9;
    }
    public static boolean atConnector(ServerPlayer player,InfrastructurePlan.Facility facility){
        if(player==null||!player.isAlive()||player.isSpectator()||!ready(player.serverLevel(),facility))return false;
        return facility.nativeEndpoint().connector().stream().anyMatch(c->player.getBlockX()==c.x()&&player.getBlockZ()==c.z()
                &&Math.abs(player.getY()-c.y())<=.75);
    }
    /** A native arrival uses a checked local dismount on the measured connector,
     * never a teleport from the berth to the remote service/parcel counter. */
    public static Vec3 localExit(ServerLevel level,InfrastructurePlan.Facility facility,Entity vehicle,Entity passenger,List<AABB> reserved){
        if(!ready(level,facility))return null;
        double half=passenger==null?.35:passenger.getBbWidth()/2.0,height=passenger==null?1.95:passenger.getBbHeight();
        // The original connector certifies one complete standing column.
        // Keep the whole passenger footprint inside that measured column.
        if(!Double.isFinite(half+height)||half>.5||height>2)return null;
        for(var c:facility.nativeEndpoint().connector().stream().sorted(Comparator.comparingDouble(c->
                vehicle.position().distanceToSqr(new Vec3(c.x()+.5,c.y(),c.z()+.5)))).toList()){
            var pos=new Vec3(c.x()+.5,c.y(),c.z()+.5);
            if(vehicle.position().distanceToSqr(pos)>36)continue;
            var box=new AABB(pos.x-half,pos.y+.01,pos.z-half,pos.x+half,pos.y+height,pos.z+half);
            if(reserved.stream().anyMatch(existing->existing.intersects(box.inflate(.2)))||!level.noCollision(passenger,box)
                    ||!level.getEntities(vehicle,box,entity->entity.isAlive()&&(entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith())).isEmpty())continue;
            reserved.add(box);return pos;
        }return null;
    }
}
