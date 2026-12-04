package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativePassengerPacketObservation;
import com.huntersandgates.transport.service.MtrTicketGuard;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=MtrTicketGuard.class,remap=false)
public abstract class ModernNativePassengerPacketObservationMixin {
    @Inject(method="allowPacket",at=@At("RETURN"))
    private static void hg$observeActualPassengerPacket(ServerPlayer player,String content,CallbackInfoReturnable<Boolean> result){
        NativePassengerPacketObservation.packet(player,content,result.getReturnValue());
    }
    @Inject(method="reject",at=@At("HEAD"))
    private static void hg$observeActualRejection(ServerPlayer player,long vehicle,String reason,CallbackInfoReturnable<Boolean> result){
        NativePassengerPacketObservation.rejection(player,vehicle,reason);
    }
}
