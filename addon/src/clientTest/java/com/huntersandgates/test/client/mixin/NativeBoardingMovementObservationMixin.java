package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.objectweb.asm.Opcodes;
import net.minecraft.world.phys.AABB;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Outside the production wrapper, observing its unchanged actual initial update and return. */
@Mixin(value=VehicleRidingMovement.class,remap=false,priority=500)
public abstract class NativeBoardingMovementObservationMixin {
    @WrapMethod(method="startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V")
    private static void huntersgates$observeMount(ObjectArrayList<AABB> boxes,long depot,long siding,long vehicle,
            int car,double x,double y,double z,double yaw,Operation<Void> original){
        boolean before=NativeBoardingRejectionObservation.nativeMountBefore(vehicle);
        original.call(boxes,depot,siding,vehicle,car,x,y,z,yaw);
        NativeBoardingRejectionObservation.nativeMountAfter(vehicle,before);
    }
    @WrapMethod(method="stopRiding()V")
    private static void huntersgates$observeNativeStop(Operation<Void> original){
        boolean matching=NativeBoardingRejectionObservation.nativeStopBefore();
        original.call();
        NativeBoardingRejectionObservation.nativeStopAfter(matching);
    }
    /** The authenticated donor has two direct writes here, outside stopRiding().
     * Observe the exact native operands and result; never suppress or replace a write. */
    @WrapOperation(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",
            at=@At(value="FIELD",target="Lorg/mtr/client/VehicleRidingMovement;ridingVehicleId:J",opcode=Opcodes.PUTSTATIC),
            require=2,allow=2)
    private static void huntersgates$observeDirectRideWrite(long value,Operation<Void> original){
        boolean matchedBefore=NativeBoardingRejectionObservation.nativeStopBefore();
        original.call(value);
        NativeBoardingRejectionObservation.nativeDirectRideWrite(value,matchedBefore);
    }
    @Inject(method="sendUpdate(Z)V",at=@At("HEAD"),require=1,allow=1)
    private static void huntersgates$observeUpdate(boolean dismount,CallbackInfo callback){
        NativeBoardingRejectionObservation.nativeUpdate(dismount);
    }
    @WrapMethod(method="canMountOn(J)Z")
    private static boolean huntersgates$observeRemount(long vehicle,Operation<Boolean> original){
        NativeBoardingRejectionObservation.canMountBegin(vehicle);
        try{
            boolean result=original.call(vehicle);
            NativeBoardingRejectionObservation.canMountReturn(vehicle,result);
            return result;
        }finally{NativeBoardingRejectionObservation.canMountEnd();}
    }
}
