package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativePassengerAdmissionObservation;
import org.mtr.client.VehicleRidingMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copies current native fields immediately around the original packet-send invocation. */
@Mixin(value=VehicleRidingMovement.class,remap=false)
public abstract class NativePassengerClientSendObservationMixin {
    @Shadow private static long ridingSidingId;
    @Shadow private static long ridingVehicleId;
    @Shadow private static int ridingVehicleCarNumber;
    @Shadow private static double ridingVehicleX;
    @Shadow private static double ridingVehicleY;
    @Shadow private static double ridingVehicleZ;
    @Shadow private static long sendPositionUpdateTime;

    @Inject(method="sendUpdate",at=@At(value="INVOKE",
            target="Lorg/mtr/registry/RegistryClient;sendPacketToServer(Lorg/mtr/packet/PacketHandler;)V"),require=1,allow=1)
    private static void hg$beforeNativeSend(boolean dismount,CallbackInfo callback){
        NativePassengerAdmissionObservation.clientSend("client_send_begin",ridingSidingId,ridingVehicleId,
                dismount?-1:ridingVehicleCarNumber,ridingVehicleX,ridingVehicleY,ridingVehicleZ,sendPositionUpdateTime,dismount);
    }

    @Inject(method="sendUpdate",at=@At(value="INVOKE",shift=At.Shift.AFTER,
            target="Lorg/mtr/registry/RegistryClient;sendPacketToServer(Lorg/mtr/packet/PacketHandler;)V"),require=1,allow=1)
    private static void hg$afterNativeSend(boolean dismount,CallbackInfo callback){
        NativePassengerAdmissionObservation.clientSend("client_send_return",ridingSidingId,ridingVehicleId,
                dismount?-1:ridingVehicleCarNumber,ridingVehicleX,ridingVehicleY,ridingVehicleZ,sendPositionUpdateTime,dismount);
    }
}
