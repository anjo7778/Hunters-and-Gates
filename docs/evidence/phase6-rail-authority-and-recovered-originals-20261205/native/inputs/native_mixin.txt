package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.phys.AABB;
import org.mtr.client.GangwayMovementPositions;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads original calls/fields at actual local start/send/stop/timer-arm/clear operations. */
@Mixin(targets="org.mtr.client.VehicleRidingMovement",remap=false)
public abstract class RailNativeProtocolObservationMixin {
    @Shadow private static long ridingVehicleId;
    @Shadow private static long ridingSidingId;
    @Shadow private static int ridingVehicleCarNumber;
    @Shadow private static long sendPositionUpdateTime;
    @Shadow private static int ridingVehicleCooldown;
    @Shadow private static float shiftHoldingTicks;
    @Shadow private static double ridingVehicleX;
    @Shadow private static double ridingVehicleY;
    @Shadow private static double ridingVehicleZ;

    @WrapMethod(method="startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V",require=1)
    private static void huntersgates$start(ObjectArrayList<?> floors,long depot,long siding,long vehicle,int car,
            double x,double y,double z,double yaw,Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginStart(depot,siding,vehicle,car,x,y,z,yaw,
                ridingVehicleId,ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,
                ridingVehicleCooldown,shiftHoldingTicks,ridingVehicleX,ridingVehicleY,ridingVehicleZ);
        boolean returned=false;
        try{original.call(floors,depot,siding,vehicle,car,x,y,z,yaw);returned=true;}
        finally{RailPassengerProtocolObservation.endStart(call,returned,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);}
    }

    @WrapOperation(method="startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V",
            at=@At(value="INVOKE",target="Lorg/mtr/client/VehicleRidingMovement;canMountOn(J)Z"),require=1,allow=1)
    private static boolean huntersgates$canMount(long vehicle,Operation<Boolean> original){
        boolean result=original.call(vehicle);
        RailPassengerProtocolObservation.startCanMount(vehicle,result);return result;
    }

    @WrapOperation(method="startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V",
            at=@At(value="INVOKE",target="Lorg/mtr/render/RenderVehicleHelper;boxContains(Lnet/minecraft/world/phys/AABB;DDD)Z"),require=1,allow=1)
    private static boolean huntersgates$boxContains(AABB box,double x,double y,double z,Operation<Boolean> original){
        boolean result=original.call(box,x,y,z);
        RailPassengerProtocolObservation.startBoxContains(box,x,y,z,result);return result;
    }


    @WrapMethod(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",require=1)
    private static void huntersgates$move(long elapsed,long vehicle,int car,ObjectArrayList<?> floors,
            GangwayMovementPositions front,GangwayMovementPositions back,GangwayMovementPositions connection,
            PositionAndRotation pose,Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginMove(elapsed,vehicle,car,floors,pose,
                ridingVehicleId,ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,
                ridingVehicleCooldown,shiftHoldingTicks,ridingVehicleX,ridingVehicleY,ridingVehicleZ);
        boolean returned=false;
        try{original.call(elapsed,vehicle,car,floors,front,back,connection,pose);returned=true;}
        finally{RailPassengerProtocolObservation.endMove(call,returned,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);}
    }

    @WrapOperation(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",
            at=@At(value="INVOKE",target="Lorg/mtr/client/VehicleRidingMovement;clampPosition(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;DDLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;)V"),require=4,allow=4)
    private static void huntersgates$clamp(ObjectArrayList<?> floors,double x,double z,ObjectArrayList<?> offsets,
            Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginClamp(floors,x,z,offsets,ridingVehicleY);
        boolean returned=false;
        try{original.call(floors,x,z,offsets);returned=true;}
        finally{RailPassengerProtocolObservation.endClamp(call,returned,offsets);}
    }

    @WrapMethod(method="sendUpdate(Z)V",require=1)
    private static void huntersgates$send(boolean exit,Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginNative("native_send_update",exit,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);boolean returned=false;
        try{original.call(exit);returned=true;}
        finally{RailPassengerProtocolObservation.endNative(call,returned,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);}
    }

    @WrapMethod(method="stopRiding()V",require=1)
    private static void huntersgates$stop(Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginNative("native_stop_riding",true,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);boolean returned=false;
        try{original.call();returned=true;}
        finally{RailPassengerProtocolObservation.endNative(call,returned,ridingVehicleId,ridingSidingId,
                ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);}
    }

    @Inject(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",
            at=@At(value="FIELD",target="Lorg/mtr/client/VehicleRidingMovement;sendPositionUpdateTime:J",
                    opcode=Opcodes.PUTSTATIC,shift=At.Shift.AFTER),require=1,allow=1)
    private static void huntersgates$timerArmed(long elapsed,long vehicle,int car,ObjectArrayList<?> floors,
            GangwayMovementPositions front,GangwayMovementPositions back,GangwayMovementPositions connection,
            PositionAndRotation pose,CallbackInfo callback){
        RailPassengerProtocolObservation.nativeWrite("native_timer_armed_after_original_write",vehicle,ridingVehicleId,
                ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);
    }

    @Inject(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",
            at=@At(value="FIELD",target="Lorg/mtr/client/VehicleRidingMovement;ridingVehicleId:J",
                    opcode=Opcodes.PUTSTATIC,ordinal=0,shift=At.Shift.AFTER),require=1,allow=1)
    private static void huntersgates$gangwayClear(long elapsed,long vehicle,int car,ObjectArrayList<?> floors,
            GangwayMovementPositions front,GangwayMovementPositions back,GangwayMovementPositions connection,
            PositionAndRotation pose,CallbackInfo callback){
        RailPassengerProtocolObservation.nativeClear(0,vehicle,ridingVehicleId,
                ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);
    }

    @Inject(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",
            at=@At(value="FIELD",target="Lorg/mtr/client/VehicleRidingMovement;ridingVehicleId:J",
                    opcode=Opcodes.PUTSTATIC,ordinal=1,shift=At.Shift.AFTER),require=1,allow=1)
    private static void huntersgates$emptyClampClear(long elapsed,long vehicle,int car,ObjectArrayList<?> floors,
            GangwayMovementPositions front,GangwayMovementPositions back,GangwayMovementPositions connection,
            PositionAndRotation pose,CallbackInfo callback){
        RailPassengerProtocolObservation.nativeClear(1,vehicle,ridingVehicleId,
                ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);
    }
}
