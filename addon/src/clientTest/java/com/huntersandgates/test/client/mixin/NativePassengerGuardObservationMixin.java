package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativePassengerAdmissionObservation;
import com.huntersandgates.transport.service.MtrTicketGuard;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the production authorization result and its original rejection reason. */
@Mixin(value=MtrTicketGuard.class,remap=false)
public abstract class NativePassengerGuardObservationMixin {
    @Inject(method="allowPacket",at=@At("HEAD"))
    private static void hg$guardReceived(ServerPlayer player,String content,CallbackInfoReturnable<Boolean> callback){
        NativePassengerAdmissionObservation.guardReceived(player,content);
    }

    @Inject(method="allowPacket",at=@At("RETURN"))
    private static void hg$guardReturned(ServerPlayer player,String content,CallbackInfoReturnable<Boolean> callback){
        NativePassengerAdmissionObservation.guardReturned(player,content,callback.getReturnValueZ());
    }

    @Inject(method="reject",at=@At("HEAD"))
    private static void hg$guardRejected(ServerPlayer player,long vehicle,String reason,CallbackInfoReturnable<Boolean> callback){
        NativePassengerAdmissionObservation.guardRejected(player,vehicle,reason);
    }
}
