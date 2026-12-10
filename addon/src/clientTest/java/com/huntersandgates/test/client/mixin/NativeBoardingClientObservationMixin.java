package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.huntersandgates.transport.service.TransportPassengerClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TransportPassengerClient.class,remap=false)
public abstract class NativeBoardingClientObservationMixin {
    @WrapMethod(method="leave")
    private static void huntersgates$observeLeave(long vehicle,boolean rejected,Operation<Void> original){
        boolean matched=NativeBoardingRejectionObservation.leaveBefore(vehicle,rejected);
        boolean unmounted=NativeBoardingRejectionObservation.leaveUnmountedBefore(vehicle,rejected);
        original.call(vehicle,rejected);
        NativeBoardingRejectionObservation.leaveAfter(vehicle,rejected,matched,unmounted);
    }
    @WrapMethod(method="mountBlocked")
    private static boolean huntersgates$observeBlocked(long vehicle,Operation<Boolean> original){
        boolean result=original.call(vehicle);
        NativeBoardingRejectionObservation.mountBlocked(vehicle,result);
        return result;
    }
    @WrapOperation(method="leave",at=@At(value="INVOKE",
            target="Lcom/huntersandgates/transport/service/mixin/MtrClientRidingAccessor;huntersgates$stopRiding()V"),require=1,allow=1)
    private static void huntersgates$observeStop(Operation<Void> original){
        original.call();
        NativeBoardingRejectionObservation.stopped();
    }
    @WrapOperation(method="leave",at=@At(value="INVOKE",target="Lorg/mtr/MTRClient;scheduleMovePlayer(Ljava/lang/Runnable;)V"),
            require=1,allow=1)
    private static void huntersgates$observeReplay(Runnable replay,Operation<Void> original){
        original.call(replay);
        NativeBoardingRejectionObservation.replayCleared(replay==null);
    }
}
