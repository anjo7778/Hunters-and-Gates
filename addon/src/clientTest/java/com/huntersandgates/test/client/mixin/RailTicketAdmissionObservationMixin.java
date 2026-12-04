package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;

/** Observes each existing authority invocation and its already-selected refusal reason once. */
@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)
public abstract class RailTicketAdmissionObservationMixin {
    @WrapMethod(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",require=1)
    private static boolean huntersgates$allow(ServerPlayer player,String content,Operation<Boolean> original){
        var call=RailPassengerProtocolObservation.beginAdmission(player,content);boolean returned=false,value=false;
        try{value=original.call(player,content);returned=true;return value;}
        finally{RailPassengerProtocolObservation.end(call,returned,value);}
    }
    @WrapMethod(method="reject(Lnet/minecraft/server/level/ServerPlayer;JLjava/lang/String;)Z",require=1)
    private static boolean huntersgates$reject(ServerPlayer player,long vehicle,String reason,Operation<Boolean> original){
        var call=RailPassengerProtocolObservation.beginRejection(player,vehicle,reason);boolean returned=false,value=false;
        try{value=original.call(player,vehicle,reason);returned=true;return value;}
        finally{RailPassengerProtocolObservation.end(call,returned,value);}
    }
}
