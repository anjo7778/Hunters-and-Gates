package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import org.mtr.core.data.VehicleRidingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rail-only returned operands from the original admission call; no repeated query. */
@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)
public abstract class RailAdmissionBoundaryObservationMixin {
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=1),
            require=1,allow=1)
    private static Object huntersgates$simulator(Optional<?> receiver,Object fallback,Operation<Object> original){
        Object value=original.call(receiver,fallback);
        try{RailPassengerProtocolObservation.admissionSimulator(value);}
        catch(Throwable ignored){RailPassengerProtocolObservation.unavailable();}
        return value;
    }

    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleRidingEntity;isOnVehicle()Z"),
            require=1,allow=1)
    private static boolean huntersgates$onVehicle(VehicleRidingEntity receiver,Operation<Boolean> original){
        boolean value=original.call(receiver);
        try{RailPassengerProtocolObservation.admissionOnVehicle(value);}
        catch(Throwable ignored){RailPassengerProtocolObservation.unavailable();}
        return value;
    }
}
