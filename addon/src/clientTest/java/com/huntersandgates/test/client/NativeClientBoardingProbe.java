package com.huntersandgates.test.client;

import com.huntersandgates.test.NativeBoardingInput;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.client.CustomResourceLoader;
import org.mtr.client.MinecraftClientData;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;

/** Pure reads of the pinned rider/scheduler fields plus the existing renderer
 * geometry APIs. Geometry calls may refresh native path/model caches; they do
 * not tick physics, mount a rider, send a packet or directly set a native
 * riding/scheduler field. */
final class NativeClientBoardingProbe {
    private static final Field VEHICLE=field("ridingVehicleId"),CAR=field("ridingVehicleCarNumber"),
            X=field("ridingVehicleX"),Y=field("ridingVehicleY"),Z=field("ridingVehicleZ"),
            SEND_AT=field("sendPositionUpdateTime");
    private NativeClientBoardingProbe() {}
    private static Field field(String name){
        try{var field=VehicleRidingMovement.class.getDeclaredField(name);field.setAccessible(true);return field;}
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native boarding field is unavailable: "+name,failure);}
    }
    static NativeBoardingInput.Reading read(){
        try{return new NativeBoardingInput.Reading(VEHICLE.getLong(null),CAR.getInt(null),
                new NativeBoardingInput.Point(X.getDouble(null),Y.getDouble(null),Z.getDouble(null)),SEND_AT.getLong(null));}
        catch(IllegalAccessException failure){throw new IllegalStateException("Cannot observe pinned native boarding state",failure);}
    }
    static Map<String,Object> facts(NativeBoardingInput.Reading reading){
        return Map.of("vehicle",Long.toString(reading.vehicle()),"car",reading.car(),
                "local",java.util.List.of(reading.local().x(),reading.local().y(),reading.local().z()),
                "scheduled_update_wall_millis",reading.scheduledAtMillis());
    }
    record Target(Vec3 direction,NativeBoardingInput.Target original) {}
    static Optional<Target> inward(NativeBoardingInput.Reading rider,AABB doorway){
        var vehicle=MinecraftClientData.getInstance().vehicles.stream().filter(v->v.getId()==rider.vehicle()).findFirst().orElse(null);
        if(vehicle==null||rider.car()<0)return Optional.empty();
        var cars=vehicle.getVehicleCarsAndPositions();if(rider.car()>=cars.size())return Optional.empty();
        var pair=cars.get(rider.car());var poses=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
        for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
            poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
        var pose=new PositionAndRotation(poses,pair.left(),vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending);
        Target[] result={null};
        CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),pair.left().getVehicleId(),resource->{
            var model=resource.left();if(!model.getId().equals(pair.left().getVehicleId()))return;
            var cache=model.getCachedVehicleResource(rider.car(),cars.size());if(cache==null)return;
            NativeBoardingInput.inward(rider.local(),box(doorway),cache.floors.stream().map(NativeClientBoardingProbe::box).toList()).ifPresent(target->{
                var p=target.local();var local=rider.local();
                var world=pose.transformForwards(new Vec3(p.x(),p.y(),p.z()),Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                var from=pose.transformForwards(new Vec3(local.x(),local.y(),local.z()),Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                // Both endpoints use one actual car pose. A stale/reconciled
                // player world position must not reverse the inward heading.
                result[0]=new Target(world.subtract(from),target);
            });
        });
        return Optional.ofNullable(result[0]);
    }
    private static NativeBoardingInput.Box box(AABB b){return new NativeBoardingInput.Box(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);}
}
