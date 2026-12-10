package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.data.TransportMode;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectObjectImmutablePair;
import org.mtr.render.PositionAndRotation;

/** Copies the armed BOAT or TRAIN renderer sample. Never runs native smoothing a second time. */
public final class NativeFerryBoardingPoseObservation {
    private static final int MAX_VEHICLES=16,MAX_CARS=16,MAX_AGE_TICKS=2;
    private static final Map<Long,Snapshot> SAMPLES=new LinkedHashMap<>();
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static ClientLevel world;
    private static boolean active;
    private static TransportMode armedMode;
    private static int unavailableReports;

    public record Car(String model,PositionAndRotation pose) {}
    public record Snapshot(VehicleExtension vehicle,ClientLevel level,long tick,long observedAtNanos,
            long originalElapsedMillis,List<Car> cars) {
        public long ageTicks(){return level.getGameTime()-tick;}
        public boolean fresh(){return Minecraft.getInstance().level==level&&ageTicks()>=0&&ageTicks()<=MAX_AGE_TICKS;}
    }

    private NativeFerryBoardingPoseObservation() {}

    public static void begin(){
        begin(TransportMode.BOAT);
    }
    public static void begin(TransportMode mode){
        if(mode!=TransportMode.BOAT&&mode!=TransportMode.TRAIN)
            throw new IllegalArgumentException("Only original BOAT and TRAIN boarding poses are observed");
        if(active&&armedMode==mode)return;
        SAMPLES.clear();world=null;unavailableReports=0;armedMode=mode;active=true;
    }
    public static void end(){active=false;armedMode=null;SAMPLES.clear();world=null;unavailableReports=0;}

    /** Called only after the original native render invocation has returned its sample. */
    public static void capture(VehicleExtension vehicle,long elapsedMillis,
            ObjectArrayList<ObjectObjectImmutablePair<VehicleCar,ObjectArrayList<Vehicle.BogiePosition>>> original) {
        if(!active||vehicle.getTransportMode()!=armedMode)return;
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(world!=level){SAMPLES.clear();world=level;unavailableReports=0;}
        try {
            if(original==null||original.isEmpty()||original.size()>MAX_CARS){SAMPLES.remove(vehicle.getId());return;}
            var cars=new ArrayList<Car>();int sign=vehicle.getReversed()?-1:1;
            for(var pair:original){
                var poses=new ObjectArrayList<PositionAndRotation>();
                for(var bogie:pair.right()){
                    var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                    poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));
                }
                // The same constructor and pitch flags used immediately afterward by native RenderVehicles.
                cars.add(new Car(pair.left().getVehicleId(),new PositionAndRotation(poses,pair.left(),
                        vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending)));
            }
            if(!SAMPLES.containsKey(vehicle.getId())&&SAMPLES.size()==MAX_VEHICLES)
                SAMPLES.remove(SAMPLES.keySet().iterator().next());
            SAMPLES.put(vehicle.getId(),new Snapshot(vehicle,level,level.getGameTime(),System.nanoTime(),elapsedMillis,List.copyOf(cars)));
        }catch(RuntimeException unavailable){
            SAMPLES.remove(vehicle.getId());
            if(unavailableReports<4){
                unavailableReports++;LOG.warn("HG_NATIVE_FERRY_RENDER_POSE_UNAVAILABLE vehicle={} exception={}",
                        vehicle.getId(),unavailable.getClass().getSimpleName());
            }
        }
    }

    public static Snapshot latest(VehicleExtension vehicle){
        var sample=SAMPLES.get(vehicle.getId());
        return sample!=null&&sample.vehicle()==vehicle&&sample.level()==Minecraft.getInstance().level?sample:null;
    }
}
