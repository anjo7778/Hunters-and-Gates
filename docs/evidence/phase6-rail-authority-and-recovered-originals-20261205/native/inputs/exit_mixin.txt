package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.huntersandgates.transport.service.TransportPassengerNetwork.Exit;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;

/** Existing server invocation and actual client payload handling are distinct original events. */
@Mixin(targets="com.huntersandgates.transport.service.TransportPassengerNetwork",remap=false)
public abstract class RailExitObservationMixin {
    @WrapMethod(method="disembark(Lnet/minecraft/server/level/ServerPlayer;J)V",require=1)
    private static void huntersgates$disembark(ServerPlayer player,long vehicle,Operation<Void> original){
        var call=RailPassengerProtocolObservation.beginDisembark(player,vehicle);boolean returned=false;
        try{original.call(player,vehicle);returned=true;}
        finally{RailPassengerProtocolObservation.end(call,returned,null);}
    }
    @WrapMethod(method="lambda$register$1(Lcom/huntersandgates/transport/service/TransportPassengerNetwork$Exit;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",require=1)
    private static void huntersgates$clientExit(Exit packet,IPayloadContext context,Operation<Void> original){
        var call=packet==null?null:RailPassengerProtocolObservation.beginClientExit(packet.vehicle());boolean returned=false;
        try{original.call(packet,context);returned=true;}
        finally{RailPassengerProtocolObservation.end(call,returned,null);}
    }
}
