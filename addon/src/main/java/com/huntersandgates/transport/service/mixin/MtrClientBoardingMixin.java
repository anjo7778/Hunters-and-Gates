package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeTransportClientClock;
import com.huntersandgates.transport.service.TransportPassengerClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned engine compatibility: send its own initial update before local cabin
 * motion; server admission still decides whether the native ride is allowed. */
@Mixin(value=VehicleRidingMovement.class,remap=false)
public abstract class MtrClientBoardingMixin {
    @WrapMethod(method="startRiding")
    private static void huntersgates$initialUpdate(ObjectArrayList<AABB> boxes,long depot,long siding,long vehicle,
            int car,double x,double y,double z,double yaw,Operation<Void> original){
        boolean wasUnmounted=VehicleRidingMovement.isRiding(0);
        original.call(boxes,depot,siding,vehicle,car,x,y,z,yaw);
        // The original engine alone checks its boxes and establishes this ID.
        // No packet is constructed/replayed here, and existing riders do not
        // emit another initial update for each rendered doorway.
        if(wasUnmounted&&vehicle!=0&&VehicleRidingMovement.isRiding(vehicle)
                &&NativeTransportClientClock.snapshot().session()!=null)
            MtrClientRidingAccessor.huntersgates$sendUpdate(false);
    }
    @Inject(method="canMountOn",at=@At("RETURN"),cancellable=true)
    private static void huntersgates$respectServerRejection(long vehicle,CallbackInfoReturnable<Boolean> result){
        if(result.getReturnValue()&&TransportPassengerClient.mountBlocked(vehicle))result.setReturnValue(false);
    }
}
