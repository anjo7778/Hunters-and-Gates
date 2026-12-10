package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.huntersandgates.transport.service.TransportPassengerNetwork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** One original registered payload dispatcher; never installs or invokes a replacement receiver. */
@Mixin(value=TransportPassengerNetwork.class,remap=false)
public abstract class NativeBoardingNetworkObservationMixin {
    @WrapMethod(method="rejected")
    private static void huntersgates$observePayload(ServerPlayer player,long vehicle,Operation<Void> original){
        NativeBoardingRejectionObservation.serverPayload(player,vehicle);
        original.call(player,vehicle);
    }
    @WrapOperation(method="*",at=@At(value="INVOKE",target="Ljava/util/function/BiConsumer;accept(Ljava/lang/Object;Ljava/lang/Object;)V"),
            require=1,allow=1)
    private static void huntersgates$observeDispatch(BiConsumer<Object,Object> receiver,Object packet,Object connection,Operation<Void> original){
        NativeBoardingRejectionObservation.dispatchBegin(packet,connection);
        try{original.call(receiver,packet,connection);}finally{NativeBoardingRejectionObservation.dispatchEnd();}
    }
}
