package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Consumer;
import org.mtr.packet.PacketBufferSender;
import org.mtr.packet.PacketHandler;
import org.mtr.packet.PacketUpdateVehicleRidingEntities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the original scheduler and each original segment byte array unchanged. */
@Mixin(targets="org.mtr.registry.RegistryClient",remap=false)
public abstract class RailPacketDispatchObservationMixin {
    @WrapOperation(method="sendPacketToServer(Lorg/mtr/packet/PacketHandler;)V",at=@At(value="INVOKE",
            target="Lorg/mtr/packet/PacketBufferSender;send(Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V"),require=1)
    private static void huntersgates$observeDispatch(PacketBufferSender sender,Consumer<byte[]> send,
            Consumer<Runnable> scheduler,Operation<Void> original,@Local(argsOnly=true) PacketHandler packet){
        RailPassengerProtocolObservation.Call call=null;
        try{
            if(packet instanceof PacketUpdateVehicleRidingEntities)
                call=RailPassengerProtocolObservation.beginPacket(((RailPacketContentAccess)(Object)packet).huntersgates$originalPacketContent());
        }catch(Throwable ignored){RailPassengerProtocolObservation.unavailable();}
        Consumer<byte[]> observed=RailPassengerProtocolObservation.observeDispatch(call,send);boolean returned=false;
        try{original.call(sender,observed,scheduler);returned=true;}
        finally{RailPassengerProtocolObservation.end(call,returned,null);}
    }
}
