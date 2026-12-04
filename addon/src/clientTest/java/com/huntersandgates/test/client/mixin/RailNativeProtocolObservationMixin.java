package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.mtr.client.GangwayMovementPositions;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads fields only at actual send/stop/timer-arm/clear operations, not on every client tick. */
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
                    opcode=Opcodes.PUTSTATIC,shift=At.Shift.AFTER),require=2,allow=2)
    private static void huntersgates$directClear(long elapsed,long vehicle,int car,ObjectArrayList<?> floors,
            GangwayMovementPositions front,GangwayMovementPositions back,GangwayMovementPositions connection,
            PositionAndRotation pose,CallbackInfo callback){
        RailPassengerProtocolObservation.nativeWrite("native_move_player_clear_after_original_write",vehicle,ridingVehicleId,
                ridingSidingId,ridingVehicleCarNumber,sendPositionUpdateTime,ridingVehicleCooldown,shiftHoldingTicks,
                ridingVehicleX,ridingVehicleY,ridingVehicleZ);
    }
}
